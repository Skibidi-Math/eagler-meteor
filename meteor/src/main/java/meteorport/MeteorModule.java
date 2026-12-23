package meteorport;

import incari.framework.Module;
import incari.framework.event.Events;
import incari.framework.game.Game;
import java.util.logging.Logger;
import org.jspecify.annotations.Nullable;

/**
 * A module from the Meteor port: Meteor's semantics on the framework's {@link Module}. A subclass
 * declares its settings and listeners in the constructor exactly as an Incari module does, then
 * reaches the game through {@link #meteor()}.
 *
 * <pre>{@code
 * public final class Flight extends MeteorModule {
 *     private final FloatSetting speed = settings().decimal("speed", "Speed", 0, 10, 0.1f, 1);
 *
 *     public Flight() {
 *         super("flight", "Flight", "Lets you fly.", MeteorCategory.MOVEMENT);
 *         tickEveryTick();
 *         on(Events.MOVE, this::onMove);
 *     }
 * }
 * }</pre>
 */
public abstract class MeteorModule extends Module {

    /** The port's shared log, for modules reporting from outside their failures. */
    public static final Logger LOG = Logger.getLogger("meteorport");

    protected MeteorModule(String id, String name, String description, MeteorCategory category) {
        super(id, name, description, category.framework());
    }

    @Override
    public boolean isMeteorPort() {
        return true;
    }

    /**
     * The game through the port's facade, or {@code null} before the adapter is ready (title
     * screen, and anything the adapter hasn't taken yet). Every listener guards with this before
     * touching the game, so a module costs nothing out of a world.
     */
    protected final @Nullable MeteorGame meteor() {
        Game game = system().game();
        return game instanceof MeteorGame portGame ? portGame : null;
    }

    /**
     * Subscribes {@link #onTick} to the game's tick while the module is enabled. Call from the
     * constructor. Modules that need nothing per tick don't call it and pay nothing.
     */
    protected final void tickEveryTick() {
        on(Events.TICK, this::onTick);
    }

    /** Runs once a tick while the module is enabled, if it called {@link #tickEveryTick()}. */
    protected void onTick() {}

    /** Tells the player something the module did, Meteor's chat feedback style. */
    protected final void info(String message) {
        feedback(message);
    }

    /** Tells the player something went wrong but the module went on. */
    protected final void warning(String message) {
        feedback(message);
    }

    /** Tells the player the module hit a problem it couldn't recover from. */
    protected final void error(String message) {
        feedback(message);
    }

    /**
     * The port's feedback: a line in the chat HUD, {@code [Module] message}, Meteor's channel. A
     * toast is the fallback when the adapter isn't up (title screen) — nothing is lost.
     */
    private void feedback(String message) {
        Game game = system().game();
        if (game instanceof MeteorGame portGame) {
            portGame.chatLine(name(), message);
        } else {
            game.showMessage(name(), message);
        }
    }
}
