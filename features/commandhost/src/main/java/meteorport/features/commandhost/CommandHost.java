package meteorport.features.commandhost;

import incari.framework.event.ChatEvent;
import incari.framework.event.Events;
import incari.framework.game.Game;
import java.util.ArrayList;
import java.util.List;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.commands.Command;
import meteorport.commands.Commands;
import org.jspecify.annotations.Nullable;

/**
 * CommandHost: makes the port's chat commands work, Meteor's command entry point.
 *
 * <p>While the game is up it hands every message the player sends to {@link Commands#dispatch};
 * the ones starting with {@link Commands#PREFIX} run a command and are cancelled, the rest are
 * plain chat and pass through untouched. The dispatcher's built-in commands (help, toggle,
 * modules, bind, friends) are registered once, when the host is enabled.
 *
 * <p>The host is an always-on part of the client, like Meteor's, and costs nothing but one prefix
 * check per sent message.
 */
public final class CommandHost extends MeteorModule {

    /** The message being dispatched, for the context's argument view. */
    private @Nullable String currentMessage;

    /** The dispatcher's view of the world, built once and reused for every command. */
    private final Command.Context context = new Command.Context() {
        @Override
        @SuppressWarnings("StringSplitter")
        public List<String> args() {
            // A simple whitespace split past the command word; dispatch parses the real args.
            String message = currentMessage;
            List<String> args = new ArrayList<>();
            if (message != null) {
                String[] parts = message.trim().split("\\s+");
                for (int i = 1; i < parts.length; i++) {
                    args.add(parts[i]);
                }
            }
            return args;
        }

        @Override
        public @Nullable MeteorGame game() {
            return meteor();
        }

        @Override
        public void info(String message) {
            show(message, false);
        }

        @Override
        public void error(String message) {
            show(message, true);
        }

        @Override
        public incari.framework.ModuleSystem system() {
            return CommandHost.this.system();
        }
    };

    public CommandHost() {
        super("commandhost", "Command Host", "Handles the port's chat commands.", MeteorCategory.MISC);
        alwaysOn();
        on(Events.CHAT_SEND, this::onChatSend);
        on(Events.LEAVE, () -> meteorport.util.WaitQueue.clear());
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        Commands.registerBuiltins();
    }

    @Override
    protected void onTick() {
        // The wait command's queue: one job per tick, in the order they were queued.
        meteorport.MeteorGame game = meteor();
        if (game != null) {
            meteorport.util.WaitQueue.tick(game);
        }
    }

    private void onChatSend(ChatEvent chat) {
        currentMessage = chat.message();
        if (Commands.dispatch(chat.message(), context)) {
            chat.cancel();
        }
        currentMessage = null;
    }

    private void show(String message, boolean error) {
        Game game = system().game();
        // The gate's channel: the same grey [Meteor] line the dispatcher prints, red when the
        // command failed, so a command reports identically whichever path armed first.
        if (game instanceof meteorport.MeteorGame portGame) {
            portGame.chatLine("Meteor", message, error);
        } else {
            game.showMessage("Meteor", message);
        }
    }
}
