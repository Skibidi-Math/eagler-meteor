// The pointer moved with a button held over a container screen: each slot a sweep enters that
// holds an item is quick-moved, as a Shift+click, at the frame's start (`frame.rs`). The sweep
// owns its drag (cancelled), so Horizon's own inventory extras don't move the slot a second time.
fn incari_shiftdrag_drag(
    game: &crate::game::Game<'_>,
    screen: &mod_api::ScreenView<'_>,
    button: i32,
    canceled: &mut bool,
) {
    use crate::game::{incari_client as c, incari_shiftdrag as m};
    if button != 0 {
        return;
    }
    // As press.rs: Horizon's own container screen's slot and stack (no native_* helper).
    let inventory = screen.id == "inventory";
    let slot = if inventory { game.inventory_target().0 } else { None };
    let carrying = game.carried.is_some();
    let (moved, sweeping) = m::drag(c::on(m::ID), carrying, slot, |s| game.slot_view(s).is_some());
    if let Some(slot) = moved {
        m::defer(slot);
    }
    *canceled |= sweeping && inventory;
}
