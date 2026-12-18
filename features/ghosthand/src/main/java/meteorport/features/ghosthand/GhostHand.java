package meteorport.features.ghosthand;

import incari.framework.event.ClickListener;
import incari.framework.event.Events;
import incari.framework.setting.BooleanSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.BlockStateView;
import meteorport.game.HitView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;

/**
 * GhostHand: opens containers through walls.
 *
 * <p>When the use click goes out and the crosshair is not already on a container, the port walks
 * the view direction cell by cell out to the interaction range, and when the first container
 * block on the path sits behind something (the crosshair's own ray stopped before it), it opens
 * that container with an interaction against its top face, Meteor's walk-and-interact.
 *
 * <p>Known gap against Meteor 1:1 (docs/meteor/PATCHES.md, P-41 mining control): Meteor replaces
 * the game's whole use action from inside its item-use event, one interaction per click, both
 * hands tried, and fires on the use key whatever it is bound to. The port can't intercept the
 * game's use yet, so it triggers on the use (right) mouse press and sends its own interaction;
 * it stands aside when the crosshair already reaches a container. Sneaking pauses it, as in
 * Meteor.
 */
public final class GhostHand extends MeteorModule {

    private static final float RANGE = 4.5f;

    private final BooleanSetting notWhileSneaking = settings()
            .bool("not-while-sneaking", "Not while sneaking", true)
            .describedAs("Pauses the module while the sneak key is held, like Meteor.");

    public GhostHand() {
        super("ghosthand", "Ghost Hand", "Opens containers through walls.", MeteorCategory.PLAYER);
        on(Events.CLICK, (ClickListener) button -> {
            if (button == ClickListener.RIGHT) {
                tryReach();
            }
        });
    }

    /** One use click: walk the view for a container the crosshair can't reach on its own. */
    private void tryReach() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || self.dead() || world == null || !self.openScreen().isEmpty()) {
            return;
        }
        if (notWhileSneaking.get() && self.sneaking()) {
            return;
        }

        // When the crosshair already reaches a container, the game opens it; the module stands by.
        HitView crosshair = self.raycast(RANGE);
        if ("block".equals(crosshair.kind())
                && hasBlockEntity(world, crosshair.blockX(), crosshair.blockY(), crosshair.blockZ())) {
            return;
        }

        double pitch = Math.toRadians(self.pitch());
        double yaw = Math.toRadians(self.yaw());
        double dirX = -Math.sin(yaw) * Math.cos(pitch);
        double dirY = -Math.sin(pitch);
        double dirZ = Math.cos(yaw) * Math.cos(pitch);
        double stepX = dirX * 0.1;
        double stepY = dirY * 0.1;
        double stepZ = dirZ * 0.1;
        double x = self.x();
        double y = self.eyeY();
        double z = self.z();

        int lastX = Integer.MIN_VALUE;
        int lastY = Integer.MIN_VALUE;
        int lastZ = Integer.MIN_VALUE;
        int steps = (int) (RANGE * 10);
        for (int i = 0; i < steps; i++) {
            x += stepX;
            y += stepY;
            z += stepZ;
            int blockX = (int) Math.floor(x);
            int blockY = (int) Math.floor(y);
            int blockZ = (int) Math.floor(z);
            if (blockX == lastX && blockY == lastY && blockZ == lastZ) {
                continue;
            }
            lastX = blockX;
            lastY = blockY;
            lastZ = blockZ;
            if (hasBlockEntity(world, blockX, blockY, blockZ)) {
                if (self.useBlock(blockX, blockY, blockZ, "up", false)) {
                    self.swingHand(false);
                }
                return;
            }
        }
    }

    private boolean hasBlockEntity(WorldView world, int x, int y, int z) {
        BlockStateView block = world.block(x, y, z);
        return !block.isAir() && !block.blockEntity().isEmpty();
    }
}
