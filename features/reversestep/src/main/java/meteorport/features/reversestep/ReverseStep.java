package meteorport.features.reversestep;

import incari.framework.event.Events;
import incari.framework.event.MovementInput;
import incari.framework.event.PlayerMove;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;

/**
 * ReverseStep: allows you to fall down blocks at a greater speed, Meteor's way.
 *
 * <p>While you stand on the ground and walk (without jumping), and a floor exists within the fall
 * distance below you, the step's downward velocity is set to the fall speed - you sink off ledges
 * and down stairs instead of stepping down. Beds don't trigger it, so you don't dive into your
 * bed. The setting counts blocks per second, as its description says.
 *
 * <p>Known gaps against Meteor 1:1: the vehicle half (snapping vehicles down too) needs the
 * vehicle move hooks (PATCHES, P-15); the ground search samples your centre column and the four
 * box corners rather than the engine's full collision scan, and Meteor's ladder-suppression flag
 * is approximated with the facade's climbing flag.
 */
public final class ReverseStep extends MeteorModule {

    private final FloatSetting fallSpeed = settings()
            .decimal("fall-speed", "Fall speed", 0, 3, 0.1f, 3)
            .describedAs("How fast to snap down, in blocks per tick.");
    private final FloatSetting fallDistance = settings()
            .decimal("fall-distance", "Fall distance", 0, 64, 0.5f, 3)
            .describedAs("The maximum fall distance this activates at.");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting vehicles = settings()
            .bool("vehicles", "Vehicles", false)
            .describedAs("Reverse steps vehicles too (needs the vehicle hook, P-15).");

    private boolean forward;
    private boolean backward;
    private boolean left;
    private boolean right;
    private boolean jumpHeld;

    public ReverseStep() {
        super(
                "reverse-step",
                "Reverse Step",
                "Allows you to fall down blocks at a greater speed.",
                MeteorCategory.MOVEMENT);
        on(Events.MOVE, this::onMove);
        on(Events.MOVEMENT, this::onMovementInput);
    }

    private void onMovementInput(MovementInput input) {
        forward = input.forward();
        backward = input.backward();
        left = input.left();
        right = input.right();
        jumpHeld = input.jump();
    }

    private void onMove(PlayerMove move) {
        if (!move.onGround() || jumpHeld || !(forward || backward || left || right)) {
            return;
        }
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null
                || world == null
                || self.dead()
                || self.climbing()
                || self.touchingWater()
                || self.touchingLava()) {
            return;
        }
        if (onBed(world, self.x(), self.y(), self.z())) {
            return;
        }
        if (!floorBelow(world, self.x(), self.y(), self.z(), (int) fallDistance.get())) {
            return;
        }
        // Meteor applies fallSpeed directly per tick (blocks per tick, default 3).
        move.setY(-fallSpeed.get());
    }

    /** Whether a solid block sits within the fall distance under any of the box's sample points. */
    private boolean floorBelow(WorldView world, double x, double y, double z, int depth) {
        double[] xs = {x, x - 0.3, x + 0.3};
        double[] zs = {z, z - 0.3, z + 0.3};
        int baseY = (int) Math.floor(y);
        for (int d = 1; d <= depth + 1; d++) {
            int cellY = baseY - d;
            for (double sx : xs) {
                for (double sz : zs) {
                    if (world.block((int) Math.floor(sx), cellY, (int) Math.floor(sz))
                            .isSolid()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Whether any block around your feet is a bed, Meteor's bed guard. */
    private boolean onBed(WorldView world, double x, double y, double z) {
        int bx = (int) Math.floor(x);
        int by = (int) Math.floor(y);
        int bz = (int) Math.floor(z);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (world.block(bx + dx, by, bz + dz).id().endsWith("_bed")) {
                    return true;
                }
            }
        }
        return false;
    }
}
