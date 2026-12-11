package incari.client.render;

import net.minecraft.client.Camera;
import net.minecraft.core.BlockPos;

/**
 * Block entities outside the view left out (ADR 0084). The game extracts and draws every block entity
 * in a section it can see, and a section is 16 blocks across: the signs, chests, banners and heads
 * beside and behind the camera in a section that reaches into view are all extracted, posed and
 * drawn, their sign text measured and laid out, every frame. Here each is first tested against the
 * view frustum, as the game tests each entity.
 *
 * <p>Nothing that would show is left out: the box tested is the block and a block more on every
 * side, and two more above, since some block entities draw outside their block (a standing banner is
 * two blocks tall, a wall banner hangs below its block, a double chest and a moving piston's block
 * reach into the next, a dragon head is bigger than a block). Block entities the game draws from
 * any distance (beacon beams, structure blocks) are drawn in their own pass, not here.
 *
 * <p>Render thread, once per block entity in view per frame: nothing allocated.
 */
public final class BlockEntityCulling {

    private static boolean enabled = true;

    private BlockEntityCulling() {}

    /** Turns the culling on or off (the page's {@code ?beculling=off}, to compare). */
    public static void setEnabled(boolean on) {
        enabled = on;
    }

    /** Hook ({@code LevelExtractor.extractVisibleBlockEntities}): whether the block entity at {@code pos} may show. */
    public static boolean visible(Camera camera, BlockPos pos) {
        if (!enabled) {
            return true;
        }
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();
        // Inside (-2) or crossing (-1) the frustum; a plane's index when wholly outside it.
        return camera.getCullFrustum().cubeInFrustum(x - 1, y - 1, z - 1, x + 2, y + 3, z + 2) < 0;
    }
}
