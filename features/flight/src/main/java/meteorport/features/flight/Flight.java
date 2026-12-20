package meteorport.features.flight;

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

/**
 * Flight: lets you fly, Meteor's way.
 *
 * <p>The Velocity behaviour drives every physics step from the movement keys: hover (zero vertical
 * velocity), rise with the jump key, sink with sneak, and a flat horizontal speed in the direction
 * you hold - sprinting multiplies it the way Meteor's fly-speed formula does. {@code
 * vertical-speed-match} uses the same multiplier up and down; {@code no-sneak} stops the sneak key
 * from reaching the game so you can't sink by accident or land.
 *
 * <p>Known gaps against Meteor 1:1: Meteor's Abilities mode flips the player's fly ability flags,
 * which the facade can't touch (PATCHES, P-17) - choosing it runs the Velocity behaviour instead.
 * The anti-kick group (dipping below the float threshold on a schedule, or rewriting the Y in the
 * move packets) needs packet construction (P-09); its settings are present and inert until then,
 * so on strict servers expect the usual fly kick while airborne long.
 */
public final class Flight extends MeteorModule {

    private enum Mode {
        /** Fly ability flags (falls back to velocity here; needs hook P-17). */
        Abilities,
        /** Drive the physics steps directly. */
        Velocity
    }

    private enum AntiKickMode {
        Normal,
        Packet,
        None
    }

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final ChoiceSetting<Mode> mode = settings()
            .choice("mode", "Mode", Mode.values(), Mode.Abilities, value -> switch (value) {
                case Abilities -> "Abilities";
                case Velocity -> "Velocity";
            });

    private final FloatSetting speed =
            settings().decimal("speed", "Speed", 0, 5, 0.01f, 0.1f).describedAs("Your speed when flying.");
    private final BooleanSetting verticalSpeedMatch = settings()
            .bool("vertical-speed-match", "Vertical speed match", false)
            .describedAs("Matches your vertical speed to your horizontal speed, otherwise uses the vanilla ratio.");
    private final BooleanSetting noSneak =
            settings().bool("no-sneak", "No sneak", false).describedAs("Prevents you from sneaking while flying.");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final ChoiceSetting<AntiKickMode> antiKickMode = settings()
            .choice(
                    "anti-kick-mode",
                    "Anti kick mode",
                    AntiKickMode.values(),
                    AntiKickMode.Packet,
                    value -> switch (value) {
                        case Normal -> "Normal";
                        case Packet -> "Packet";
                        case None -> "None";
                    })
            .describedAs("Needs the move-packet hook (P-09) to work; inert until then.");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final IntSetting antiKickDelay = settings()
            .integer("anti-kick-delay", "Anti kick delay", 1, 200, 20)
            .describedAs("Ticks between anti-kick dips (needs the move-packet hook, P-09).");

    private boolean forward;
    private boolean backward;
    private boolean left;
    private boolean right;
    private boolean jumpHeld;
    private boolean sneakHeld;
    private boolean sprintHeld;

    public Flight() {
        super("flight", "Flight", "Lets you fly. NoFall is recommended with this module.", MeteorCategory.MOVEMENT);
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
        sprintHeld = input.sprint();
        if (noSneak.get()) {
            input.setSneak(false);
        }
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
            vertical = speed.get() * (verticalSpeedMatch.get() ? 10 : 5);
        } else if (sneakHeld && !noSneak.get()) {
            vertical = -speed.get() * (verticalSpeedMatch.get() ? 10 : 5);
        }
        move.setY(vertical);

        double horizontal = speed.get() * (sprintHeld ? 15 : 10);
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
