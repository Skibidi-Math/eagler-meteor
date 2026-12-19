// A key, as the module's keys hear it: down and up, not the system's repeats.
fn incari_schematics_key(game: &mut crate::game::Game<'_>, key: &str, action: mod_api::KeyAction) {
    let pressed = match action {
        mod_api::KeyAction::Press => true,
        mod_api::KeyAction::Release => false,
        mod_api::KeyAction::Repeat => return,
    };
    crate::game::incari_schematics_world::key(game, key, pressed);
}
