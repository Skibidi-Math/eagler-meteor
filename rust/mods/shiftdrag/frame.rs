// The quick-moves the sweep decided since the last frame (`drag.rs`), as Horizon's own inventory
// extras click: an ordinary QUICK_MOVE, a ContainerClick on a server.
fn incari_shiftdrag_frame(game: &mut crate::game::Game<'_>) {
    crate::game::incari_shiftdrag::take_pending(|slot| {
        game.tweak_click(slot, 0, horizon_client::menu::Input::QuickMove);
    });
}
