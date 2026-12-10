// The pointer moved with a button held over a container screen: each slot a sweep enters that
// holds an item is quick-moved, as a Shift+click. The sweep owns its drag (cancelled), so Horizon's
// own inventory extras don't move the slot a second time.
fn incari_shiftdrag_drag(game: &mut crate::game::Game<'_>, screen: &str, button: i32, canceled: &mut bool) {
    use crate::game::{incari_client as c, incari_shiftdrag as m};
    if button != 0 {
        return;
    }
    // As press.rs: Horizon's own container screen's slot, stack and click (no native_* helper),
    // the click its inventory extras make: an ordinary QUICK_MOVE, a ContainerClick on a server.
    let slot = if screen == "inventory" { game.inventory_target().0 } else { None };
    let carrying = game.carried.is_some();
    let (moved, sweeping) = m::drag(c::on(m::ID), carrying, slot, |s| game.slot_view(s).is_some());
    if let Some(slot) = moved {
        game.tweak_click(slot, 0, horizon_client::menu::Input::QuickMove);
    }
    *canceled |= sweeping && screen == "inventory";
}
