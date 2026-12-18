package meteorport.features.spider;

import incari.framework.event.Events;
import incari.framework.event.MovementInput;
import incari.framework.event.PlayerMove;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;

/**
 * Spider: allows you to climb walls like a spider, Meteor's way.
 *
 * <p>While you push against a wall, the step's upward velocity is pinned to the climb speed, so
 * you walk up any vertical surface at a steady pace. The port finds the wall by reading the
 * blocks in front of you along your motion (at your feet and at eye height), which matches
 * Meteor's horizontal-collision trigger for the ordinary walk-into-a-wall case.
 *
 * <p>Known gap against Meteor 1:1: Meteor reads the engine's horizontal-collision flag directly
 * (PATCHES, P-17); the port infers contact from block reads, so grazing a wall at a very shallow
 * angle - colliding without a block squarely ahead - climbs a tick late. Climbing while inside
 * water or lava is left to vanilla, as in Meteor.
 */
public final class Spider extends MeteorModule {

    private final FloatSetting speed = settings()
            .decimal("climb-speed", "Climb speed", 0, 1, 0.01f, 0.2f)
            .describedAs("The speed you go up blocks.");

    private boolean forward;
    private boolean backward;
    private boolean left;
    private boolean right;

    public Spider() {
        super("spider", "Spider", "Allows you to climb walls like a spider.", MeteorCategory.MOVEMENT);
        on(Events.MOVE, this::onMove);
        on(Events.MOVEMENT, this::onMovementInput);
    }

    private void onMovementInput(MovementInput input) {
        forward = input.forward();
        backward = input.backward();
        left = input.left();
        right = input.right();
    }

    private void onMove(PlayerMove move) {
        if (!forward && !backward && !left && !right) {
            return;
        }
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || world == null || self.dead() || self.touchingWater() || self.touchingLava()) {
            return;
        }
        if (move.y() >= speed.get()) {
            return;
        }
        if (!wallAhead(world, self, move)) {
            return;
        }
        move.setY(speed.get());
    }

    /** Whether a solid block sits squarely ahead of the step's motion, at feet or eye height. */
    private boolean wallAhead(WorldView world, SelfView self, PlayerMove move) {
        double hx = move.x();
        double hz = move.z();
        double length = Math.hypot(hx, hz);
        double dirX;
        double dirZ;
        if (length > 0.01) {
            dirX = hx / length;
            dirZ = hz / length;
        } else {
            double yaw = Math.toRadians(self.yaw());
            dirX = -Math.sin(yaw);
            dirZ = Math.cos(yaw);
        }
        double probeX = self.x() + dirX * 0.7;
        double probeZ = self.z() + dirZ * 0.7;
        int floorX = (int) Math.floor(probeX);
        int floorZ = (int) Math.floor(probeZ);
        int feetY = (int) Math.floor(self.y());
        return world.block(floorX, feetY, floorZ).isSolid()
                || world.block(floorX, feetY + 1, floorZ).isSolid();
    }
}
