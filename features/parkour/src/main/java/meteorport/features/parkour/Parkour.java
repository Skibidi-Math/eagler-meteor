package meteorport.features.parkour;

import incari.framework.event.Events;
import incari.framework.event.MovementInput;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;

/**
 * Parkour: automatically jumps at the edges of blocks, Meteor's way.
 *
 * <p>While you walk on the ground and neither jump nor sneak, the module checks whether your
 * footbox - shrunk by the edge distance and pushed half a block down - would find nothing to
 * stand on if you took one more step; when that happens it jumps for you, so you leave the edge
 * at the last possible moment. Corner sampling stands in for Meteor's exact collision scan.
 *
 * <p>No known behavior gaps: the ground read goes through the facade's block views, and the
 * jump is the same {@code jumpFromGround} call Meteor makes. The edge-distance setting means the
 * same thing: how far from the edge the jump fires.
 */
public final class Parkour extends MeteorModule {

    /** Half the player's box width, minus a hair, as Meteor's box math leaves it. */
    private static final double HALF_WIDTH = 0.3;

    private final FloatSetting edgeDistance = settings()
            .decimal("edge-distance", "Edge distance", 0.001f, 0.1f, 0.001f, 0.001f)
            .describedAs("How far from the edge you jump.");

    private boolean jumpHeld;
    private boolean sneakHeld;

    public Parkour() {
        super("parkour", "Parkour", "Automatically jumps at the edges of blocks.", MeteorCategory.MOVEMENT);
        tickEveryTick();
        on(Events.MOVEMENT, this::onMovementInput);
    }

    private void onMovementInput(MovementInput input) {
        jumpHeld = input.jump();
        sneakHeld = input.sneak();
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || world == null || self.dead() || !self.onGround() || jumpHeld || sneakHeld) {
            return;
        }

        double half = HALF_WIDTH - edgeDistance.get();
        double groundY = Math.floor(self.y() - 0.5);
        if (groundUnder(world, self.x(), self.z(), half, groundY)) {
            return;
        }
        self.jump();
    }

    /** Whether any of the five sample points under the shrunken footbox is solid. */
    private boolean groundUnder(WorldView world, double x, double z, double half, double groundY) {
        int blockY = (int) groundY;
        if (solidAt(world, x, z, blockY)) {
            return true;
        }
        if (half <= 0) {
            return false;
        }
        return solidAt(world, x - half, z - half, blockY)
                || solidAt(world, x + half, z - half, blockY)
                || solidAt(world, x - half, z + half, blockY)
                || solidAt(world, x + half, z + half, blockY);
    }

    private boolean solidAt(WorldView world, double x, double z, int y) {
        return world.block((int) Math.floor(x), y, (int) Math.floor(z)).isSolid();
    }
}
