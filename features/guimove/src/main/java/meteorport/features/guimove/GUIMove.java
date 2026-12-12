package meteorport.features.guimove;

import incari.framework.event.Events;
import incari.framework.event.MovementInput;
import incari.framework.event.PlayerMove;
import incari.framework.setting.BooleanSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;

/**
 * GUIMove: lets you keep walking while a screen is open, Meteor's way.
 *
 * <p>When you open an inventory (or any other screen), the port replays the movement keys you had
 * held when it opened: the walk direction carries on at the pace you were going, and with the
 * {@code jump}, {@code sneak} and {@code sprint} options on, those keys keep acting too - the hop
 * re-fires on the ground, the sneak and sprint flow into the game's own input. When the screen
 * closes, your real keys take over again.
 *
 * <p>Known gaps against Meteor 1:1: Meteor passes your live key presses through while the screen
 * is open; the framework has no key setters or key events yet (PATCHES, P-14), so the port
 * replays the snapshot from screen-open instead - start moving, then open the screen. Screens
 * with a text field (chat, signs, anvils) can't be told apart from containers by name yet, so
 * they replay too; Meteor's arrow-key rotation needs both P-14 and a turn channel for it.
 */
public final class GUIMove extends MeteorModule {

    private final BooleanSetting jump = settings().bool("jump", "Jump", true)
            .describedAs("Allows you to jump while in GUIs.");
    private final BooleanSetting sneak = settings().bool("sneak", "Sneak", true)
            .describedAs("Allows you to sneak while in GUIs.");
    private final BooleanSetting sprint = settings().bool("sprint", "Sprint", true)
            .describedAs("Allows you to sprint while in GUIs.");

    private boolean forward;
    private boolean backward;
    private boolean left;
    private boolean right;
    private boolean jumpHeld;
    private boolean screenOpen;
    private double pace = 0.215;

    public GUIMove() {
        super("gui-move", "GUI Move", "Allows you to keep moving while in GUIs.", MeteorCategory.MOVEMENT);
        tickEveryTick();
        on(Events.MOVE, this::onMove);
        on(Events.MOVEMENT, this::onMovementInput);
    }

    @Override
    protected void onDisable() {
        screenOpen = false;
        forward = backward = left = right = jumpHeld = false;
    }

    private void onMovementInput(MovementInput input) {
        MeteorGame game = meteor();
        SelfView self = game == null ? null : game.self();
        if (self == null || input.forward() || input.backward() || input.left() || input.right()) {
            // Real keys reach the game while it's open: remember them instead of the snapshot.
            forward = input.forward();
            backward = input.backward();
            left = input.left();
            right = input.right();
            jumpHeld = input.jump();
        }
        if (screenOpen && sneak.get()) {
            input.setSneak(true);
        }
        if (screenOpen && sprint.get()) {
            input.setSprint(true);
        }
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead()) {
            screenOpen = false;
            return;
        }
        boolean open = !self.openScreen().isEmpty();
        if (open && !screenOpen) {
            // The screen just opened: freeze the walk direction and pace as they were.
            pace = Math.max(Math.hypot(self.velX(), self.velZ()), 0.215);
        }
        screenOpen = open;
    }

    private void onMove(PlayerMove move) {
        if (!screenOpen || (!forward && !backward && !left && !right)) {
            return;
        }
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead()) {
            return;
        }

        float yaw = self.yaw();
        int forwardSign = forward == backward ? 0 : (forward ? 1 : -1);
        int strafeSign = left == right ? 0 : (right ? 1 : -1);
        double dirX = -Math.sin(Math.toRadians(yaw)) * forwardSign
                - Math.sin(Math.toRadians(yaw + 90)) * strafeSign;
        double dirZ = Math.cos(Math.toRadians(yaw)) * forwardSign
                + Math.cos(Math.toRadians(yaw + 90)) * strafeSign;
        double length = Math.hypot(dirX, dirZ);
        if (length > 0.001) {
            double speed = sprint.get() ? pace * 1.3 : pace;
            move.setX(dirX / length * speed);
            move.setZ(dirZ / length * speed);
        }
        if (jump.get() && jumpHeld && move.onGround()) {
            move.setY(0.42);
        }
    }
}
