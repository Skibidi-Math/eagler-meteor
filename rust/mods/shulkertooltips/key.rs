// Shift, for Only with Shift: down and up, not the system's repeats.
fn incari_shulkertooltips_key(key: &str, action: mod_api::KeyAction) {
    let pressed = match action {
        mod_api::KeyAction::Press => true,
        mod_api::KeyAction::Release => false,
        mod_api::KeyAction::Repeat => return,
    };
    crate::game::incari_shulkertooltips::shift_key(key, pressed);
}
