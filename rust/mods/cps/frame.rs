// The clicks per second for the HUD, once a frame before it's drawn: Horizon's counter needs the
// game mutably, which the HUD's hook doesn't lend.
fn incari_cps_frame(game: &mut crate::game::Game<'_>) {
    let (left, right) = game.native_clicks();
    crate::game::incari_cps::set_clicks(left, right);
}
