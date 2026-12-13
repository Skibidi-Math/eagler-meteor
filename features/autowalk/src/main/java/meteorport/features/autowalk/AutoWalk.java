package meteorport.features.autowalk;

import incari.framework.event.Events;
import incari.framework.event.MovementInput;
import incari.framework.event.PlayerMove;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;

/**
 * AutoWalk: automatically walks forward, Meteor's way.
 *
 * <p>Simple mode walks in the chosen direction without you holding a key: the module steers the
 * physics step's horizontal velocity along the direction (your current walking speed when moving,
 * a normal walk pace when idle), so collisions, sneaking and water still behave. It can turn
 * itself off when you touch a movement key, when your Y level changes, and refuses to walk into
 * unloaded chunks.
 *
 * <p>Known gaps against Meteor 1:1: Meteor holds the direction keys down; the framework's
 * movement input has no key setters yet (PATCHES, P-14), so the port steers velocity instead -
 * the visible walking is the same but the client-side input flags aren't. Smart mode needs a
 * pathing engine (Baritone) the port doesn't bundle: choosing it warns and turns the module off.
 */
public final class AutoWalk extends MeteorModule {

    private enum Mode {
        /** Walk in a fixed direction. */
        Simple,
        /** Path toward a goal (needs Baritone; not available here). */
        Smart
    }

    private enum Direction {
        Forwards,
        Backwards,
        Left,
        Right
    }

    private final ChoiceSetting<Mode> mode = settings()
            .choice("mode", "Mode", Mode.values(), Mode.Simple, value -> switch (value) {
                case Simple -> "Simple";
                case Smart -> "Smart";
            });
    private final ChoiceSetting<Direction> direction = settings()
            .choice(
                    "simple-direction",
                    "Simple direction",
                    Direction.values(),
                    Direction.Forwards,
                    value -> switch (value) {
                        case Forwards -> "Forwards";
                        case Backwards -> "Backwards";
                        case Left -> "Left";
                        case Right -> "Right";
                    });
    private final BooleanSetting disableOnInput = settings()
            .bool("disable-on-input", "Disable on input", false)
            .describedAs("Turns the module off when you press a movement key yourself.");
    private final BooleanSetting disableOnY = settings()
            .bool("disable-on-y-change", "Disable on Y change", false)
            .describedAs("Turns the module off when you move vertically.");
    private final BooleanSetting waitForChunks = settings()
            .bool("no-unloaded-chunks", "No unloaded chunks", true)
            .describedAs("Stops you from walking into unloaded chunks.");

    private double lastY = Double.NaN;
    private boolean anyDirectionKey;

    public AutoWalk() {
        super("auto-walk", "Auto Walk", "Automatically walks forward.", MeteorCategory.MOVEMENT);
        tickEveryTick();
        on(Events.MOVE, this::onMove);
        on(Events.MOVEMENT, this::onMovementInput);
    }

    @Override
    protected void onEnable() {
        lastY = Double.NaN;
    }

    private void onMovementInput(MovementInput input) {
        anyDirectionKey = input.forward() || input.backward() || input.left() || input.right();
        if (!disableOnInput.get() || !anyDirectionKey) {
            return;
        }
        MeteorGame game = meteor();
        SelfView self = game == null ? null : game.self();
        if (self != null && self.openScreen().isEmpty()) {
            toggle();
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
            return;
        }
        if (mode.get() == Mode.Smart) {
            info("Smart mode needs a pathing engine, which the port doesn't have yet.");
            toggle();
            return;
        }
        if (disableOnY.get() && !Double.isNaN(lastY) && self.y() != lastY) {
            toggle();
            return;
        }
        lastY = self.y();
    }

    private void onMove(PlayerMove move) {
        if (mode.get() != Mode.Simple) {
            return;
        }
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || world == null || self.dead()) {
            return;
        }

        float yaw = self.yaw();
        double dirX =
                switch (direction.get()) {
                    case Forwards -> -Math.sin(Math.toRadians(yaw));
                    case Backwards -> Math.sin(Math.toRadians(yaw));
                    case Left -> -Math.sin(Math.toRadians(yaw - 90));
                    case Right -> -Math.sin(Math.toRadians(yaw + 90));
                };
        double dirZ =
                switch (direction.get()) {
                    case Forwards -> Math.cos(Math.toRadians(yaw));
                    case Backwards -> -Math.cos(Math.toRadians(yaw));
                    case Left -> Math.cos(Math.toRadians(yaw - 90));
                    case Right -> Math.cos(Math.toRadians(yaw + 90));
                };

        if (waitForChunks.get()) {
            int chunkX = (int) Math.floor((self.x() + dirX * 0.6) / 16);
            int chunkZ = (int) Math.floor((self.z() + dirZ * 0.6) / 16);
            if (!world.isLoaded(chunkX, chunkZ)) {
                move.setX(0);
                move.setZ(0);
                return;
            }
        }

        double speed = Math.max(Math.hypot(move.x(), move.z()), 0.215);
        move.setX(dirX * speed);
        move.setZ(dirZ * speed);
    }
}
