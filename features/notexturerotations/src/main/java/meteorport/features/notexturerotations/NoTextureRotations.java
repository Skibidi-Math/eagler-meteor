package meteorport.features.notexturerotations;

import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;

/**
 * No Texture Rotations: removes texture rotations based on position, DupersUnited's
 * NoTextureRotations.
 *
 * <p>Some servers (and a few block kinds) pick a texture's rotation from the block's position
 * hash, and a pattern in the rotations can tell a duper where a block came from. While it's on,
 * every block seeds its model draw with the mod's fixed {@code 67L} instead of its position
 * &mdash; its {@code getSeed} mixin &mdash; so no rotation or plant offset carries its position
 * in it, and the module rebuilds the terrain's compiled meshes as it turns on and off &mdash;
 * the mod's {@code invalidateCompiledGeometry} &mdash; so the rotations re-evaluate around the
 * change.
 */
public final class NoTextureRotations extends MeteorModule {

    public NoTextureRotations() {
        super(
                "notexturerotations",
                "No Texture Rotations",
                "Removes texture rotations based on position.",
                MeteorCategory.RENDER);
    }

    @Override
    protected void onEnable() {
        apply(true);
    }

    @Override
    protected void onDisable() {
        apply(false);
    }

    /** The mod's pair: the uniform seed on (or off), then the terrain rebuilt around it. */
    private void apply(boolean on) {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        game.setUniformBlockSeeds(on);
        game.refreshTerrain();
    }
}
