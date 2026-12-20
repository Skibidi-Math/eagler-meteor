// Incari's Shift Drag for the Rust build (ADR 0068, 0069), as features/shiftdrag does it: with
// Shift held as the left button goes down on a slot, every other slot the pointer then sweeps over
// is quick-moved too, as if Shift+clicked, until the button comes up. The game quick-moves the
// pressed slot itself. Without Shift at the press, or with items on the pointer, the game's own
// drags are left alone. No game types: rust/lib.rs tests it.

use std::cell::Cell;

/// The module's id, as the Java client's profiles name it.
pub const ID: &str = "shiftdrag";

/// One held left button over a container screen's slots: whether its press started a sweep, and
/// the slot the pointer was last over during it, so each is moved once as it's entered.
#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
pub struct Sweep {
    sweeping: bool,
    last: Option<usize>,
}

impl Sweep {
    /// The left button went down over `slot` (None: beside the slots). A sweep starts only from a
    /// slot, with Shift down and nothing on the pointer; a module that's off forgets any sweep.
    pub fn press(&mut self, on: bool, shift: bool, carrying: bool, slot: Option<usize>) {
        if !on {
            *self = Self::default();
            return;
        }
        self.sweeping = shift && !carrying && slot.is_some();
        self.last = slot;
    }

    /// The pointer moved with the left button held, now over `slot`: the slot to quick-move, if
    /// it's newly entered during a sweep and holds an item (`has_item`, asked only then). Between
    /// slots the last one is kept, so coming back into it moves nothing.
    pub fn drag(
        &mut self,
        on: bool,
        carrying: bool,
        slot: Option<usize>,
        has_item: impl FnOnce(usize) -> bool,
    ) -> Option<usize> {
        if !on {
            *self = Self::default();
            return None;
        }
        let slot = slot?;
        if !self.sweeping || carrying || self.last == Some(slot) {
            return None;
        }
        self.last = Some(slot);
        has_item(slot).then_some(slot)
    }

    /// Whether the held press is a sweep: its drag is the module's, not the game's.
    pub fn sweeping(&self) -> bool {
        self.sweeping
    }
}

thread_local! {
    /// The game's one pointer's sweep (the window's thread: never a lock).
    static SWEEP: Cell<Sweep> = const { Cell::new(Sweep { sweeping: false, last: None }) };
}

/// `Sweep::press` on the game's sweep.
pub fn press(on: bool, shift: bool, carrying: bool, slot: Option<usize>) {
    SWEEP.with(|s| {
        let mut sweep = s.get();
        sweep.press(on, shift, carrying, slot);
        s.set(sweep);
    });
}

/// `Sweep::drag` on the game's sweep, and whether the drag is the sweep's (`Sweep::sweeping`).
pub fn drag(
    on: bool,
    carrying: bool,
    slot: Option<usize>,
    has_item: impl FnOnce(usize) -> bool,
) -> (Option<usize>, bool) {
    SWEEP.with(|s| {
        let mut sweep = s.get();
        let moved = sweep.drag(on, carrying, slot, has_item);
        s.set(sweep);
        (moved, sweep.sweeping())
    })
}

/// Quick-moves a sweep decided but hasn't clicked yet: Horizon's drag hook lends the game only to
/// read, so the clicks wait for the frame's start (`render_frame_pre`), in the order entered.
/// Room for a fast sweep's few slots between two frames; more are dropped (fixed, no allocation).
#[derive(Clone, Copy)]
struct Pending {
    slots: [usize; 8],
    len: usize,
}

thread_local! {
    static PENDING: Cell<Pending> = const { Cell::new(Pending { slots: [0; 8], len: 0 }) };
}

/// Queues `slot`'s quick-move for [`take_pending`].
pub fn defer(slot: usize) {
    PENDING.with(|p| {
        let mut pending = p.get();
        if pending.len < pending.slots.len() {
            pending.slots[pending.len] = slot;
            pending.len += 1;
        }
        p.set(pending);
    });
}

/// The queued quick-moves, in order, emptying the queue.
pub fn take_pending(mut each: impl FnMut(usize)) {
    let pending = PENDING.with(|p| {
        p.replace(Pending {
            slots: [0; 8],
            len: 0,
        })
    });
    for &slot in &pending.slots[..pending.len] {
        each(slot);
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn press_on(sweep: &mut Sweep, shift: bool, carrying: bool, slot: Option<usize>) {
        sweep.press(true, shift, carrying, slot);
    }

    fn drag_moves(sweep: &mut Sweep, slot: Option<usize>, has_item: bool) -> bool {
        sweep.drag(true, false, slot, |_| has_item).is_some()
    }

    #[test]
    fn moves_each_slot_swept_once_as_it_is_entered() {
        let mut s = Sweep::default();
        // The game moves the pressed slot; the module never moves it again.
        press_on(&mut s, true, false, Some(3));
        assert!(!drag_moves(&mut s, Some(3), true));
        assert!(drag_moves(&mut s, Some(4), true));
        assert!(!drag_moves(&mut s, Some(4), true));
        assert!(drag_moves(&mut s, Some(5), true));
        // Between slots, then back into the last one: nothing new entered.
        assert!(!drag_moves(&mut s, None, false));
        assert!(!drag_moves(&mut s, Some(5), true));
        assert!(drag_moves(&mut s, Some(6), true));
    }

    #[test]
    fn skips_empty_slots() {
        let mut s = Sweep::default();
        press_on(&mut s, true, false, Some(0));
        assert!(!drag_moves(&mut s, Some(1), false));
        assert!(drag_moves(&mut s, Some(2), true));
    }

    #[test]
    fn asks_about_the_item_only_for_a_newly_entered_slot() {
        let mut s = Sweep::default();
        press_on(&mut s, true, false, Some(0));
        assert_eq!(
            s.drag(true, false, Some(0), |_| panic!("not entered")),
            None
        );
        assert_eq!(s.drag(true, false, Some(1), |slot| slot == 1), Some(1));
    }

    #[test]
    fn leaves_the_games_drags_alone() {
        let mut s = Sweep::default();
        // No Shift at the press: the game's one-per-slot drag.
        press_on(&mut s, false, false, Some(0));
        assert!(!drag_moves(&mut s, Some(1), true));
        assert!(!s.sweeping());
        // Items on the pointer: the game spreads them.
        press_on(&mut s, true, true, Some(0));
        assert!(!drag_moves(&mut s, Some(1), true));
        // Pressed beside the slots.
        press_on(&mut s, true, false, None);
        assert!(!drag_moves(&mut s, Some(1), true));
        // Items on the pointer during the sweep: nothing moves.
        press_on(&mut s, true, false, Some(0));
        assert_eq!(s.drag(true, true, Some(1), |_| true), None);
    }

    #[test]
    fn a_new_press_ends_the_sweep() {
        let mut s = Sweep::default();
        press_on(&mut s, true, false, Some(0));
        assert!(drag_moves(&mut s, Some(1), true));
        press_on(&mut s, false, false, Some(7));
        assert!(!drag_moves(&mut s, Some(2), true));
    }

    #[test]
    fn off_moves_nothing() {
        let mut s = Sweep::default();
        s.press(false, true, false, Some(0));
        assert_eq!(s.drag(false, false, Some(1), |_| true), None);
        // Turned off mid-sweep: the sweep is forgotten, as Java's onDisable.
        press_on(&mut s, true, false, Some(0));
        assert_eq!(s.drag(false, false, Some(1), |_| true), None);
        assert!(!s.sweeping());
        assert_eq!(s.drag(true, false, Some(2), |_| true), None);
    }

    #[test]
    fn the_games_sweep_runs_through_the_free_functions() {
        press(true, true, false, Some(0));
        assert_eq!(drag(true, false, Some(1), |_| true), (Some(1), true));
        assert_eq!(drag(true, false, Some(1), |_| true), (None, true));
        press(true, false, false, Some(0));
        assert_eq!(drag(true, false, Some(2), |_| true), (None, false));
    }

    #[test]
    fn deferred_moves_come_back_in_order_once() {
        defer(3);
        defer(7);
        let mut seen = Vec::new();
        take_pending(|slot| seen.push(slot));
        assert_eq!(seen, [3, 7]);
        take_pending(|_| panic!("taken twice"));
    }
}
