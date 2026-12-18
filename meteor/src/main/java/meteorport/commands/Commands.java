package meteorport.commands;

import java.util.ArrayList;
import java.util.List;
import meteorport.util.FriendSystem;
import org.jspecify.annotations.Nullable;

/**
 * The port's command dispatcher, Meteor's chat commands: a message starting with {@link #PREFIX}
 * never reaches the server, and instead runs a command. The CommandHost module (features/commandhost)
 * keeps the listener subscribed; {@code dispatch} parses and runs.
 */
public final class Commands {

    /** The prefix that turns a chat message into a command. */
    public static final String PREFIX = ".";

    private static final List<Command> COMMANDS = new ArrayList<>();

    private Commands() {}

    /** Adds a command. Re-registering a name replaces the old one. */
    public static void register(Command command) {
        for (int i = 0; i < COMMANDS.size(); i++) {
            if (COMMANDS.get(i).name().equals(command.name())) {
                COMMANDS.set(i, command);
                return;
            }
        }
        COMMANDS.add(command);
    }

    /** Every registered command, in registration order. */
    public static List<Command> all() {
        return new ArrayList<>(COMMANDS);
    }

    /**
     * The command for {@code name}, or null.
     */
    public static @Nullable Command get(String name) {
        for (Command command : COMMANDS) {
            if (command.name().equals(name)) {
                return command;
            }
        }
        return null;
    }

    /**
     * Parses {@code message} and runs the command it names.
     *
     * @return true when the message was a command (the caller cancels the send), false when it was
     *     plain chat
     */
    @SuppressWarnings("StringSplitter")
    public static boolean dispatch(String message, Command.Context context) {
        if (!message.startsWith(PREFIX)) {
            return false;
        }
        String body = message.substring(PREFIX.length()).trim();
        if (body.isEmpty()) {
            context.info("Commands: " + names());
            return true;
        }
        String[] parts = java.util.regex.Pattern.compile("\\s+").split(body.trim());
        String name = parts[0].toLowerCase(java.util.Locale.ROOT);
        Command command = get(name);
        if (command == null) {
            context.error("Unknown command '" + name + "'. Commands: " + names());
            return true;
        }
        List<String> args = new ArrayList<>();
        for (int i = 1; i < parts.length; i++) {
            args.add(parts[i]);
        }
        try {
            command.run(new ParsedContext(context, args));
        } catch (RuntimeException e) {
            context.error("Command '" + name + "' failed: " + e.getMessage());
        }
        return true;
    }

    private static String names() {
        StringBuilder names = new StringBuilder();
        for (Command command : COMMANDS) {
            if (names.length() > 0) {
                names.append(", ");
            }
            names.append(PREFIX).append(command.name());
        }
        return names.toString();
    }

    /** The dispatcher's own commands, registered once the host module turns on. */
    public static void registerBuiltins() {
        register(new Command("help", "help [command]", "Lists commands, or one command's usage.", context -> {
            if (context.args().isEmpty()) {
                context.info("Commands: " + names());
                return;
            }
            Command command = get(context.args().get(0).toLowerCase(java.util.Locale.ROOT));
            if (command == null) {
                context.error("Unknown command.");
                return;
            }
            context.info(command.usage() + " - " + command.description());
        }));
        register(new Command("toggle", "toggle <module>", "Turns a module on or off.", context -> {
            if (context.args().isEmpty()) {
                context.error("Usage: .toggle <module>");
                return;
            }
            var module = context.system().module(context.args().get(0).toLowerCase(java.util.Locale.ROOT));
            if (module == null) {
                context.error("No module called '" + context.args().get(0) + "'.");
                return;
            }
            module.toggle();
            context.info(module.name() + " turned " + (module.isEnabled() ? "on" : "off") + ".");
        }));
        register(new Command("modules", "modules", "Lists every module.", context -> {
            StringBuilder names = new StringBuilder();
            for (var module : context.system().modules()) {
                if (names.length() > 0) {
                    names.append(", ");
                }
                names.append(module.id());
            }
            context.info("Modules: " + names);
        }));
        register(new Command(
                "bind",
                "bind <module> <key>",
                "Binds a module's toggle key. <key> is a key name or 'none'.",
                context -> {
                    if (context.args().size() < 2) {
                        context.error("Usage: .bind <module> <key>");
                        return;
                    }
                    var module = context.system().module(context.args().get(0).toLowerCase(java.util.Locale.ROOT));
                    if (module == null) {
                        context.error("No module called '" + context.args().get(0) + "'.");
                        return;
                    }
                    var setting = module.settings().get("toggle");
                    if (setting instanceof incari.framework.setting.KeySetting keySetting) {
                        var key = incari.framework.setting.Key.decode(
                                context.args().get(1));
                        if (key == null) {
                            context.error("Unknown key '" + context.args().get(1) + "'.");
                            return;
                        }
                        keySetting.set(key);
                        context.info(
                                module.name() + " bound to " + context.args().get(1) + ".");
                    } else {
                        context.error("The module has no toggle key.");
                    }
                }));
        register(new Command(
                "friends", "friends <add|remove|list|clear> [name]", "Manages the friends list.", context -> {
                    if (context.args().isEmpty()) {
                        context.error("Usage: .friends <add|remove|list|clear> [name]");
                        return;
                    }
                    String action = context.args().get(0).toLowerCase(java.util.Locale.ROOT);
                    switch (action) {
                        case "add" -> {
                            if (context.args().size() < 2) {
                                context.error("Usage: .friends add <name>");
                                return;
                            }
                            context.info(
                                    FriendSystem.add(context.args().get(1)) ? "Friend added." : "Already a friend.");
                        }
                        case "remove" -> {
                            if (context.args().size() < 2) {
                                context.error("Usage: .friends remove <name>");
                                return;
                            }
                            context.info(
                                    FriendSystem.remove(context.args().get(1)) ? "Friend removed." : "Not a friend.");
                        }
                        case "list" -> context.info("Friends: " + String.join(", ", FriendSystem.all()));
                        case "clear" -> {
                            FriendSystem.clear();
                            context.info("Friends cleared.");
                        }
                        default -> context.error("Unknown action '" + action + "'.");
                    }
                }));
    }

    /** One parsed call. */
    private record ParsedContext(Command.Context base, List<String> args) implements Command.Context {

        @Override
        public List<String> args() {
            return args;
        }

        @Override
        public meteorport.MeteorGame game() {
            return base.game();
        }

        @Override
        public void info(String message) {
            base.info(message);
        }

        @Override
        public void error(String message) {
            base.error(message);
        }

        @Override
        public incari.framework.ModuleSystem system() {
            return base.system();
        }
    }
}
