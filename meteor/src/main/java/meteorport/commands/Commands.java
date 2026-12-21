package meteorport.commands;

import incari.framework.ModuleSystem;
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
    /** Alias -> a command's primary name (Meteor's commands carry short aliases, s for settings). */
    private static final java.util.Map<String, String> ALIASES = new java.util.HashMap<>();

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

    /** Registers {@code command} and answers {@code aliases} with it, as Meteor's commands do. */
    public static void register(Command command, String... aliases) {
        register(command);
        for (String alias : aliases) {
            ALIASES.put(alias.toLowerCase(java.util.Locale.ROOT), command.name());
        }
    }

    /** Every registered command, in registration order. */
    public static List<Command> all() {
        return new ArrayList<>(COMMANDS);
    }

    /**
     * The command for {@code name}, or null. An alias answers with its command.
     */
    public static @Nullable Command get(String name) {
        String wanted = name.toLowerCase(java.util.Locale.ROOT);
        String aliased = ALIASES.get(wanted);
        if (aliased != null) {
            wanted = aliased;
        }
        for (Command command : COMMANDS) {
            if (command.name().equals(wanted)) {
                return command;
            }
        }
        return null;
    }

    /**
     * The hook-side gate: a message starting with the prefix runs a command and never reaches
     * the game's send, and never fires {@code CHAT_SEND} (Meteor: a prefixed message is not a
     * SendMessageEvent). Everything else passes through unchanged.
     *
     * @param system the module system the commands act on, or null for none
     * @return the message to go on with, or null to drop it
     */
    public static @Nullable String dispatchHook(String message, @Nullable ModuleSystem system) {
        if (!message.startsWith(PREFIX) || system == null) {
            return message;
        }
        Command.Context context = new Command.Context() {
            @Override
            @SuppressWarnings("StringSplitter")
            public List<String> args() {
                String[] parts = message.trim().split("\\s+");
                List<String> args = new ArrayList<>();
                for (int i = 1; i < parts.length; i++) {
                    args.add(parts[i]);
                }
                return args;
            }

            @Override
            public meteorport.MeteorGame game() {
                return system.game() instanceof meteorport.MeteorGame portGame ? portGame : null;
            }

            @Override
            public void info(String text) {
                feedback(system, text);
            }

            @Override
            public void error(String text) {
                feedback(system, text);
            }

            @Override
            public ModuleSystem system() {
                return system;
            }
        };
        dispatch(message, context);
        return null;
    }

    /** Command feedback, Meteor's chat lines: grey {@code [Meteor]} prefix, chat HUD. */
    private static void feedback(ModuleSystem system, String message) {
        if (system.game() instanceof meteorport.MeteorGame portGame) {
            portGame.chatLine("Meteor", message);
        } else if (system.game() != null) {
            system.game().showMessage("Meteor", message);
        }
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
        register(new Command(
                "commands", "commands", "Lists every command.", context -> context.info("Commands: " + names())));
        register(new Command(
                "settings",
                "settings <module> [setting] [value]",
                "Views a module's settings, or changes one (Meteor's settings command).",
                SettingsCommand::run),
                "s");
        register(new Command("fov", "fov <1-180>", "Changes your field of view.", context -> {
            if (context.args().isEmpty()) {
                context.error("Usage: .fov <1-180>");
                return;
            }
            int fov;
            try {
                fov = Integer.parseInt(context.args().get(0).trim());
            } catch (NumberFormatException e) {
                context.error("'" + context.args().get(0) + "' isn't a whole number.");
                return;
            }
            meteorport.MeteorGame game = context.game();
            if (game == null) {
                context.error("No world is joined.");
                return;
            }
            context.info(game.setFov(fov)
                    ? "Field of view set to " + fov + "."
                    : "The field of view is 1 to 180.");
        }));
        register(new Command(
                "gamemode",
                "gamemode <survival|creative|adventure|spectator>",
                "Changes your gamemode client-side (Meteor's gm command).",
                context -> {
                    if (context.args().isEmpty()) {
                        context.error("Usage: .gamemode <survival|creative|adventure|spectator>");
                        return;
                    }
                    meteorport.MeteorGame game = context.game();
                    if (game == null) {
                        context.error("No world is joined.");
                        return;
                    }
                    String mode = context.args().get(0).toLowerCase(java.util.Locale.ROOT);
                    if (game.setGamemode(mode)) {
                        context.info("Gamemode changed to " + mode + " (client-side).");
                    } else {
                        context.error(
                                "Unknown gamemode '" + mode + "'. The four: survival, creative, adventure, spectator.");
                    }
                }),
                "gm");
        register(new Command("say", "say <message>", "Sends the rest of the line as chat.", context -> {
            if (context.args().isEmpty()) {
                context.error("Usage: .say <message>");
                return;
            }
            meteorport.MeteorGame game = context.game();
            if (game == null) {
                context.error("No world is joined.");
                return;
            }
            game.sendChat(String.join(" ", context.args()));
        }));
        register(new Command("disconnect", "disconnect", "Leaves the server right now.", context -> {
            meteorport.MeteorGame game = context.game();
            if (game == null) {
                context.error("No world is joined.");
                return;
            }
            game.disconnect("Disconnected by " + PREFIX + "disconnect");
        }));
        register(new Command("binds", "binds", "Lists every module with a key bound.", context -> {
            StringBuilder binds = new StringBuilder();
            for (var module : context.system().modules()) {
                var setting = module.settings().get("toggle");
                if (setting instanceof incari.framework.setting.KeySetting key
                        && !key.get().equals(incari.framework.setting.Key.NONE)) {
                    if (binds.length() > 0) {
                        binds.append(", ");
                    }
                    binds.append(module.id()).append("=").append(key.get().encode());
                }
            }
            context.info(binds.isEmpty() ? "No module has a key bound." : "Binds: " + binds);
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
