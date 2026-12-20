// Players are posed for the mods (and `render_player_post` asked) only while there's something to
// show: the player wears something, others' cosmetics show and Incari players are about, or an
// emote plays. At the end of the frame's `begin_entity_frame`, which set what Horizon's mods want.
fn incari_cosmetics_listened(value: ()) {
    use incari_core::cosmetics::{wardrobe, world};
    let (own, others) = wardrobe::with(|w| (!w.worn().is_empty(), w.show_others()));
    if own
        || world::with(|w| w.any_playing())
        || (others && incari_core::online::with(|o| !o.world_players().is_empty()))
    {
        FRAME.with_borrow_mut(|frame| frame.listened.player_post = true);
    }
    value
}
