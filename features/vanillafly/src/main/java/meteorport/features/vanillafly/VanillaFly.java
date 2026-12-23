package meteorport.features.vanillafly;

import incari.framework.event.Events;
import incari.framework.event.MovementInput;
import incari.framework.event.PlayerMove;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;

/**
 * Vanilla Fly: allows you to fly, DupersUnited's VanillaFly.
 *
 * <p>The mod flips the player's fly abilities on ({@code mayfly}, the flying speed, {@code
 * onUpdateAbilities}) and off again, the way creative flight behaves; a lenient server plays
 * along. The ability write sits below the port's events (PATCHES P-17's reads grow writes the day
 * they land), so the port flies by driving the physics step instead &mdash; the same behaviour the
 * port's Flight runs in its Velocity mode &mdash; scaled to the mod's Speed setting (0.1 to 10,
 * 1 default). On strict servers that expect real creative flight, expect the difference the
 * honest README records.
 */
public final class VanillaFly extends MeteorModule {

    private final FloatSetting speed = settings()
            .decimal("speed", "Speed", 0.1f, 10, 0.1f, 1)
            .describedAs("How fast you fly; the mod's 0.1 to 10.");

    /** The speed setting, as the test's window. */
    FloatSetting speedSetting() {
        return speed;
    }

    private boolean forward;
    private boolean backward;
    private boolean left;
    private boolean right;
    private boolean jumpHeld;
    private boolean sneakHeld;

    public VanillaFly() {
        super("vanillafly", "Vanilla Fly", "Allows you to fly.", MeteorCategory.MOVEMENT);
        on(Events.MOVE, this::onMove);
        on(Events.MOVEMENT, this::onMovementInput);
    }

    private void onMovementInput(MovementInput input) {
        forward = input.forward();
        backward = input.backward();
        left = input.left();
        right = input.right();
        jumpHeld = input.jump();
        sneakHeld = input.sneak();
    }

    private void onMove(PlayerMove move) {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead() || "spectator".equals(self.gameMode())) {
            return;
        }

        double vertical = 0;
        if (jumpHeld) {
            vertical = speed.get() * 5;
        } else if (sneakHeld) {
            vertical = -speed.get() * 5;
        }
        move.setY(vertical);

        double horizontal = speed.get() * 10;
        double x = 0;
        double z = 0;
        if (forward != backward || left != right) {
            float yaw = self.yaw();
            double dirX = -Math.sin(Math.toRadians(yaw));
            double dirZ = Math.cos(Math.toRadians(yaw));
            double strafeX = -Math.sin(Math.toRadians(yaw + 90));
            double strafeZ = Math.cos(Math.toRadians(yaw + 90));
            x = dirX * (forward ? horizontal : 0)
                    - dirX * (backward ? horizontal : 0)
                    + strafeX * (right ? horizontal : 0)
                    - strafeX * (left ? horizontal : 0);
            z = dirZ * (forward ? horizontal : 0)
                    - dirZ * (backward ? horizontal : 0)
                    + strafeZ * (right ? horizontal : 0)
                    - strafeZ * (left ? horizontal : 0);
            double length = Math.hypot(x, z);
            if (length > horizontal) {
                x = x / length * horizontal;
                z = z / length * horizontal;
            }
        }
        move.setX(x);
        move.setZ(z);
    }
}
