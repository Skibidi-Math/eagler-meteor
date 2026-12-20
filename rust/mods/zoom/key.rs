// A key, as the module's keys hear it: down and up, not the system's repeats.
fn incari_zoom_key(game: &mut crate::game::Game<'_>, key: &str, action: mod_api::KeyAction) {
    let pressed = match action {
        mod_api::KeyAction::Press => true,
        mod_api::KeyAction::Release => false,
        mod_api::KeyAction::Repeat => return,
    };
    crate::game::incari_zoom_keys::key(game, key, pressed);
}
