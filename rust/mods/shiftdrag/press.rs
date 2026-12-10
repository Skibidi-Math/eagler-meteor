// The left button went down over a container screen: a sweep starts when Shift is down, the
// pointer is empty and over a slot. The game quick-moves that slot itself.
fn incari_shiftdrag_press(
    game: &crate::game::Game<'_>,
    screen: &horizon_client::mod_api::NativeScreenView<'_>,
    button: i32,
    modifiers: u32,
) {
    use crate::game::{incari_client as c, incari_shiftdrag as m};
    if button != 0 {
        return;
    }
    // Only the container screens ("inventory": every server, block and mod window), not the
    // creative screen, whose Destroy Item slot a Shift+click would wipe the inventory with.
    // Horizon has no native_* helper for the hovered slot or the pointer's stack: these are its
    // own container screen's (`inventory_target`, `carried`), which injection mods click by.
    let slot = if screen.id == "inventory" { game.inventory_target().0 } else { None };
    m::press(c::on(m::ID), modifiers & 1 != 0, game.carried.is_some(), slot);
}
