// A mouse button, by the name a key setting gives it, to the same keys as the keyboard's.
fn incari_waypoints_mouse(game: &mut crate::game::Game<'_>, button: i32, pressed: bool) {
    if let Some(key) = crate::game::incari_client::mouse_name(button) {
        crate::game::incari_waypoints_world::key(game, key, pressed);
    }
}
