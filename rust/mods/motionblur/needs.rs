// While Motion Blur is on, the world pass keeps its depth for the world_drawn hook.
fn incari_motionblur_needs(needs: &mut crate::render::RenderNeeds) {
    if horizon_client_render::incari_motionblur::strength() > 0.0 {
        needs.world_depth = true;
    }
}
