package meteorport.features.step;

import incari.framework.event.Events;
import incari.framework.event.MovementInput;
import incari.framework.event.PlayerMove;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.FloatSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;

/**
 * Step: allows you to walk up full blocks instantly, Meteor's way.
 *
 * <p>While you walk into a wall that is exactly one block tall with room above it, the step's
 * upward velocity is lifted to a jump impulse, which carries you onto the block in one smooth
 * motion - Meteor's active-when rules (always, only sneaking, only not sneaking) and its safe
 * step (no stepping while low on health) come along. The climb velocity scales with the height
 * setting below one block.
 *
 * <p>Known gaps against Meteor 1:1: Meteor raises the engine's step-height attribute, which makes
 * the step truly instant and silent (PATCHES, P-16, the movement-shape hooks); the port's assist
 * is a powered climb, visible and jump-paced. Safe step checks your health only - Meteor also
 * simulates stepping toward end crystals, which needs the explosion-damage walk the facade can't
 * do for the player yet.
 */
public final class Step extends MeteorModule {

    private enum ActiveWhen {
        Always,
        Sneaking,
        NotSneaking
    }

    /** The vanilla jump impulse: enough to land on top of one block. */
    private static final double CLIMB_VELOCITY = 0.42;

    private final FloatSetting height = settings()
            .decimal("height", "Height", 0, 2.5f, 0.25f, 1.25f)
            .describedAs("Step height; the assist scales below one block and holds above it.");
    private final ChoiceSetting<ActiveWhen> activeWhen = settings()
            .choice("active-when", "Active when", ActiveWhen.values(), ActiveWhen.Always, value -> switch (value) {
                case Always -> "Always";
                case Sneaking -> "Sneaking";
                case NotSneaking -> "Not sneaking";
            });
    private final BooleanSetting safeStep =
            settings().bool("safe-step", "Safe step", false).describedAs("Doesn't let you step while low on health.");
    private final IntSetting stepHealth = settings()
            .integer("step-health", "Step health", 1, 36, 5)
            .describedAs("The health you stop being able to step at.");

    private boolean forward;
    private boolean backward;
    private boolean left;
    private boolean right;
    private boolean sneakHeld;

    public Step() {
        super("step", "Step", "Allows you to walk up full blocks instantly.", MeteorCategory.MOVEMENT);
        on(Events.MOVE, this::onMove);
        on(Events.MOVEMENT, this::onMovementInput);
    }

    private void onMovementInput(MovementInput input) {
        forward = input.forward();
        backward = input.backward();
        left = input.left();
        right = input.right();
        sneakHeld = input.sneak();
    }

    private void onMove(PlayerMove move) {
        if (!move.onGround() || !(forward || backward || left || right) || move.y() > 0.1) {
            return;
        }
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || world == null || self.dead() || self.climbing()) {
            return;
        }
        boolean sneaking = sneakHeld || self.sneaking();
        boolean work =
                switch (activeWhen.get()) {
                    case Always -> true;
                    case Sneaking -> sneaking;
                    case NotSneaking -> !sneaking;
                };
        if (!work || (safeStep.get() && self.health() + self.absorption() <= stepHealth.get())) {
            return;
        }

        double velocity = Math.min(height.get(), 1) * CLIMB_VELOCITY;
        if (velocity <= 0 || move.y() >= velocity) {
            return;
        }
        if (!steppableWall(world, self, move)) {
            return;
        }
        move.setY(velocity);
    }

    /** Whether the motion direction meets a one-block wall with clearance above it. */
    private boolean steppableWall(WorldView world, SelfView self, PlayerMove move) {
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
        int x = (int) Math.floor(self.x() + dirX * 0.7);
        int z = (int) Math.floor(self.z() + dirZ * 0.7);
        int feetY = (int) Math.floor(self.y());
        return world.block(x, feetY, z).isSolid()
                && !world.block(x, feetY + 1, z).isSolid()
                && !world.block(x, feetY + 2, z).isSolid();
    }
}
