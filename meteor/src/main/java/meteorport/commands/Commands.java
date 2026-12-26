package meteorport.commands;

import incari.framework.ModuleSystem;
import java.util.ArrayList;
import java.util.List;
import meteorport.MeteorGame;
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
    /**
     * While true, a dispatch is already running: a command that sends chat (say, and any module
     * path that fires {@code CHAT_SEND} with a prefixed message) must not re-enter and run a
     * second command, Meteor parses the prefix once per message.
     */
    private static boolean dispatching;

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
                feedbackError(system, text);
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

    /** The same line as an error, Meteor's red {@code ChatUtils.error}. */
    private static void feedbackError(ModuleSystem system, String message) {
        if (system.game() instanceof meteorport.MeteorGame portGame) {
            portGame.chatLine("Meteor", message, true);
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
        if (!message.startsWith(PREFIX) || dispatching) {
            return false;
        }
        String body = message.substring(PREFIX.length()).trim();
        if (body.isEmpty()) {
            context.info("Commands (" + COMMANDS.size() + "): " + names());
            return true;
        }
        String[] parts = java.util.regex.Pattern.compile("\\s+").split(body.trim());
        String name = parts[0].toLowerCase(java.util.Locale.ROOT);
        Command command = get(name);
        if (command == null) {
            context.error("Command with name " + name + " doesn't exist (type " + PREFIX + "commands for the list).");
            return true;
        }
        List<String> args = new ArrayList<>();
        for (int i = 1; i < parts.length; i++) {
            args.add(parts[i]);
        }
        dispatching = true;
        try {
            command.run(new ParsedContext(context, args));
        } catch (RuntimeException e) {
            context.error("Command '" + name + "' failed: " + e.getMessage());
        } finally {
            dispatching = false;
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
                context.info("Commands (" + COMMANDS.size() + "): " + names());
                return;
            }
            Command command = get(context.args().get(0).toLowerCase(java.util.Locale.ROOT));
            if (command == null) {
                context.error("Unknown command.");
                return;
            }
            context.info(command.usage() + " - " + command.description());
        }));
        register(
                new Command("toggle", "toggle <module> [on|off]", "Toggles a module.", context -> {
                    if (context.args().isEmpty()) {
                        context.error("Usage: .toggle <module> [on|off]");
                        return;
                    }
                    String arg = context.args().get(0).toLowerCase(java.util.Locale.ROOT);
                    if (arg.equals("all")) {
                        // Meteor's .toggle all on|off: every module one way.
                        boolean on = context.args().size() < 2
                                || !context.args().get(1).equalsIgnoreCase("off");
                        for (var module : context.system().modules()) {
                            if (!module.isAlwaysOn()) {
                                module.setEnabled(on);
                            }
                        }
                        context.info("All modules toggled " + (on ? "on" : "off") + ".");
                        return;
                    }
                    var module = context.system().module(arg);
                    if (module == null) {
                        context.error("Module with name " + arg + " doesn't exist.");
                        return;
                    }
                    Boolean force = context.args().size() > 1
                            ? switch (context.args().get(1).toLowerCase(java.util.Locale.ROOT)) {
                                case "on", "true", "1" -> true;
                                case "off", "false", "0" -> false;
                                default -> null;
                            }
                            : null;
                    if (force != null) {
                        module.setEnabled(force);
                    } else {
                        module.toggle();
                    }
                    context.info("Toggled " + module.name() + " " + (module.isEnabled() ? "on" : "off") + ".");
                }),
                "t");
        register(
                new Command("modules", "modules", "Lists every module.", context -> {
                    int count = 0;
                    StringBuilder names = new StringBuilder();
                    for (var module : context.system().modules()) {
                        if (module.isAlwaysOn()) {
                            continue;
                        }
                        if (names.length() > 0) {
                            names.append(", ");
                        }
                        names.append(module.id());
                        count++;
                    }
                    context.info("--- Modules (" + count + ") ---");
                    context.info(names.toString());
                }),
                "features");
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
                                    FriendSystem.add(context.args().get(1))
                                            ? "Added " + context.args().get(1) + " to friends."
                                            : context.args().get(1) + " is already your friend.");
                        }
                        case "remove" -> {
                            if (context.args().size() < 2) {
                                context.error("Usage: .friends remove <name>");
                                return;
                            }
                            context.info(
                                    FriendSystem.remove(context.args().get(1))
                                            ? "Removed " + context.args().get(1) + " from friends."
                                            : context.args().get(1) + " isn't your friend.");
                        }
                        case "list" -> {
                            var all = FriendSystem.all();
                            context.info("--- Friends (" + all.size() + ") ---");
                            for (String friend : all) {
                                context.info(friend);
                            }
                        }
                        case "clear" -> {
                            FriendSystem.clear();
                            context.info("Friends cleared.");
                        }
                        default -> context.error("Unknown action '" + action + "'.");
                    }
                }));
        register(new Command("commands", "commands", "Lists every command.", context -> {
            context.info("--- Commands (" + COMMANDS.size() + ") ---");
            context.info(names());
        }));
        register(
                new Command(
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
            // Meteor's fov command is silent; a value it can't set errors instead.
            if (!game.setFov(fov)) {
                context.error("FOV is 1-180, not " + fov + ".");
            }
        }));
        register(
                new Command(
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
                                // Meteor's gamemode command is silent.
                            } else {
                                context.error("Unknown gamemode '" + mode
                                        + "'. The four: survival, creative, adventure, spectator.");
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
            // Meteor sends the raw packet: the text goes out verbatim, even when it starts with
            // the command prefix, and no send event fires.
            game.sendChatSilently(String.join(" ", context.args()));
        }));
        register(
                new Command("disconnect", "disconnect [reason]", "Leaves the server right now.", context -> {
                    meteorport.MeteorGame game = context.game();
                    if (game == null) {
                        context.error("No world is joined.");
                        return;
                    }
                    game.disconnect(
                            context.args().isEmpty() ? "Disconnected by user." : String.join(" ", context.args()));
                }),
                "dc");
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
        register(new Command(
                "rotation",
                "rotation [set <direction>] [set|add <pitch> [yaw]]",
                "Sets or shifts your view's angles, Meteor's rotation command.",
                context -> {
                    meteorport.MeteorGame game = context.game();
                    meteorport.game.SelfView self = game == null ? null : game.self();
                    if (self == null) {
                        context.error("No world is joined.");
                        return;
                    }
                    // Meteor: no args prints the angles; set takes a compass word or pitch
                    // (then yaw); add shifts pitch (then yaw). Pitch comes first, as in Meteor.
                    if (context.args().isEmpty()) {
                        context.info("Yaw " + self.yaw() + ", pitch " + self.pitch() + ".");
                        return;
                    }
                    String mode = context.args().get(0).toLowerCase(java.util.Locale.ROOT);
                    if (!mode.equals("set") && !mode.equals("add")) {
                        context.error("Usage: .rotation <set|add> <direction|pitch> [yaw]");
                        return;
                    }
                    if (context.args().size() < 2) {
                        context.error("Usage: .rotation " + mode + " <direction|pitch> [yaw]");
                        return;
                    }
                    float pitch;
                    float yaw;
                    String first = context.args().get(1).toLowerCase(java.util.Locale.ROOT);
                    if (mode.equals("set")) {
                        // A compass word: north 0, east 90, south 180, west 270, up -90, down 90.
                        float wordYaw =
                                switch (first) {
                                    case "north" -> 0f;
                                    case "east" -> 90f;
                                    case "south" -> 180f;
                                    case "west" -> 270f;
                                    default -> Float.NaN;
                                };
                        if (!Float.isNaN(wordYaw)) {
                            float wordPitch =
                                    switch (first) {
                                        case "up" -> -90f;
                                        case "down" -> 90f;
                                        default -> 0f;
                                    };
                            self.setRotation(wrapDegrees(wordYaw), wordPitch);
                            return;
                        }
                    }
                    try {
                        pitch = Float.parseFloat(first);
                        yaw = context.args().size() > 2
                                ? Float.parseFloat(context.args().get(2))
                                : self.yaw();
                    } catch (NumberFormatException e) {
                        context.error("Angles are numbers: yaw any, pitch -90 to 90.");
                        return;
                    }
                    pitch = Math.max(-90f, Math.min(90f, pitch));
                    if (mode.equals("add")) {
                        yaw = wrapDegrees(self.yaw() + yaw);
                        pitch = Math.max(-90f, Math.min(90f, self.pitch() + pitch));
                    } else {
                        yaw = wrapDegrees(yaw);
                    }
                    self.setRotation(yaw, pitch);
                }));
        register(
                new Command(
                        "waypoint",
                        "waypoint <list|add|delete|toggle> [name]",
                        "Manages the world's waypoints.",
                        context -> {
                            if (context.args().isEmpty()) {
                                context.error("Usage: .waypoint <list|add|delete|toggle> [name]");
                                return;
                            }
                            incari.framework.waypoint.Waypoints store =
                                    context.system().waypoints();
                            String action = context.args().get(0).toLowerCase(java.util.Locale.ROOT);
                            switch (action) {
                                case "list" -> {
                                    var all = store.all();
                                    context.info("--- Waypoints (" + all.size() + ") ---");
                                    for (var waypoint : all) {
                                        context.info(waypoint.name() + " (" + waypoint.x() + ", " + waypoint.y() + ", "
                                                + waypoint.z() + ")" + (waypoint.isVisible() ? "" : " (hidden)"));
                                    }
                                }
                                case "add" -> {
                                    meteorport.MeteorGame game = context.game();
                                    meteorport.game.SelfView self = game == null ? null : game.self();
                                    meteorport.game.WorldView world = game == null ? null : game.worldView();
                                    if (self == null || world == null || store.world() == null) {
                                        context.error("No world is joined.");
                                        return;
                                    }
                                    int x = (int) Math.floor(self.x());
                                    int y = (int) Math.floor(self.y());
                                    int z = (int) Math.floor(self.z());
                                    String name = context.args().size() > 1
                                            ? String.join(
                                                    " ",
                                                    context.args()
                                                            .subList(
                                                                    1,
                                                                    context.args()
                                                                            .size()))
                                            : "Waypoint " + (store.all().size() + 1);
                                    var waypoint = new incari.framework.waypoint.Waypoint(
                                            name,
                                            x,
                                            y,
                                            z,
                                            world.dimension(),
                                            incari.framework.waypoint.Waypoint.COLORS.get(
                                                    store.all().size()
                                                            % incari.framework.waypoint.Waypoint.COLORS.size()),
                                            incari.framework.hud.Shape.CIRCLE);
                                    store.add(waypoint);
                                    context.info("Added waypoint " + waypoint.name() + ".");
                                }
                                case "delete" -> {
                                    if (context.args().size() < 2) {
                                        context.error("Usage: .waypoint delete <name>");
                                        return;
                                    }
                                    String name = String.join(
                                            " ",
                                            context.args()
                                                    .subList(1, context.args().size()));
                                    incari.framework.waypoint.Waypoint found = findWaypoint(store, name);
                                    if (found == null) {
                                        context.error("No waypoint called " + name + ".");
                                        return;
                                    }
                                    store.delete(name);
                                    context.info("Deleted waypoint " + found.name() + ".");
                                }
                                case "toggle" -> {
                                    if (context.args().size() < 2) {
                                        context.error("Usage: .waypoint toggle <name>");
                                        return;
                                    }
                                    String name = String.join(
                                            " ",
                                            context.args()
                                                    .subList(1, context.args().size()));
                                    incari.framework.waypoint.Waypoint found = findWaypoint(store, name);
                                    if (found == null) {
                                        context.error("No waypoint called " + name + ".");
                                        return;
                                    }
                                    found.setVisible(!found.isVisible());
                                    context.info(found.name() + (found.isVisible() ? " shown." : " hidden."));
                                }
                                default -> context.error("Unknown action '" + action + "'.");
                            }
                        }),
                "wp");
        register(new Command(
                "profiles", "profiles <list|load|create|delete> [name]", "Manages the module profiles.", context -> {
                    if (context.args().isEmpty()) {
                        context.error("Usage: .profiles <list|load|create|delete> [name]");
                        return;
                    }
                    String action = context.args().get(0).toLowerCase(java.util.Locale.ROOT);
                    switch (action) {
                        case "list" -> {
                            var names = context.system().profiles();
                            context.info("--- Profiles (" + names.size() + ") ---");
                            for (String name : names) {
                                context.info(name.equals(context.system().activeProfile()) ? name + " (active)" : name);
                            }
                        }
                        case "load", "select" -> {
                            if (context.args().size() < 2) {
                                context.error("Usage: .profiles load <name>");
                                return;
                            }
                            String name = context.args().get(1);
                            context.info(
                                    context.system().switchProfile(name)
                                            ? "Loaded profile " + name + "."
                                            : "No profile called " + name + ".");
                        }
                        case "create", "new", "save" -> {
                            if (context.args().size() < 2) {
                                context.error("Usage: .profiles create <name>");
                                return;
                            }
                            String name = context.args().get(1);
                            context.info(
                                    context.system().createProfile(name)
                                            ? "Created profile " + name + "."
                                            : "Couldn't create profile " + name + ".");
                        }
                        case "delete" -> {
                            if (context.args().size() < 2) {
                                context.error("Usage: .profiles delete <name>");
                                return;
                            }
                            String name = context.args().get(1);
                            context.info(
                                    context.system().deleteProfile(name)
                                            ? "Deleted profile " + name + "."
                                            : "Couldn't delete profile " + name + ".");
                        }
                        default -> context.error("Unknown action '" + action + "'.");
                    }
                }));
        register(new Command(
                "drop",
                "drop [slot|hand|offhand|hotbar|inventory|armor|all]",
                "Drops the held item, a slot's, or a named group of them.",
                context -> {
                    meteorport.MeteorGame game = context.game();
                    meteorport.game.SelfView self = game == null ? null : game.self();
                    if (self == null) {
                        context.error("No world is joined.");
                        return;
                    }
                    if (self.gameMode().equals("spectator")) {
                        context.error("Can't drop items while in spectator.");
                        return;
                    }
                    // The mod's own two forms: bare drops the held item (a throw click on the
                    // inventory menu's hotbar slot), a number drops that slot's (its screen
                    // numbering: 0-8 the hotbar, 9-35 the inventory, 36-44 the hotbar again,
                    // 45 the offhand; under 9 names the hotbar slot it means).
                    if (context.args().isEmpty()) {
                        int hotbar = self.selectedSlot();
                        game.sendClickSlot(-1, -1, 36 + hotbar, 1, "throw");
                        context.info("Dropped held item in hotbar slot " + hotbar + ".");
                        return;
                    }
                    Integer slot = number(context.args().get(0));
                    if (slot != null) {
                        if (slot < 0 || slot > 90) {
                            context.error("The slot is 0 to 90.");
                            return;
                        }
                        game.sendClickSlot(-1, -1, slot < 9 ? 36 + slot : slot, 1, "throw");
                        context.info("Dropped item in slot " + slot + ".");
                        return;
                    }
                    String what = context.args().get(0).toLowerCase(java.util.Locale.ROOT);
                    switch (what) {
                        case "hand" -> self.dropSlot(self.selectedSlot(), true);
                        case "offhand" -> self.dropSlot(40, true);
                        case "hotbar" -> {
                            for (int i = 0; i < 9; i++) {
                                self.dropSlot(i, true);
                            }
                        }
                        case "inventory" -> {
                            for (int i = 9; i < 36; i++) {
                                self.dropSlot(i, true);
                            }
                        }
                        case "armor" -> {
                            for (int i = 36; i < 40; i++) {
                                self.dropSlot(i, true);
                            }
                        }
                        case "all" -> {
                            for (int i = 0; i < 41; i++) {
                                self.dropSlot(i, true);
                            }
                        }
                        default ->
                            context.error("Unknown slot '" + what + "'. Use a number 0-90, or"
                                    + " hand|offhand|hotbar|inventory|armor|all.");
                    }
                }));
        register(new Command(
                "reset", "reset <module|all> [setting]", "Resets a module's settings to their defaults.", context -> {
                    if (context.args().isEmpty()) {
                        context.error("Usage: .reset <module|all> [setting]");
                        return;
                    }
                    String arg = context.args().get(0).toLowerCase(java.util.Locale.ROOT);
                    String settingId =
                            context.args().size() > 1 ? context.args().get(1).toLowerCase(java.util.Locale.ROOT) : null;
                    if (arg.equals("all")) {
                        for (var module : context.system().modules()) {
                            for (var setting : module.settings()) {
                                if (!setting.isHidden()) {
                                    setting.reset();
                                }
                            }
                        }
                        context.info("Every module's settings are back to their defaults.");
                        return;
                    }
                    var module = context.system().module(arg);
                    if (module == null) {
                        context.error("Module with name " + arg + " doesn't exist.");
                        return;
                    }
                    if (settingId == null) {
                        for (var setting : module.settings()) {
                            if (!setting.isHidden()) {
                                setting.reset();
                            }
                        }
                        context.info(module.name() + "'s settings are back to their defaults.");
                        return;
                    }
                    var setting = module.settings().get(settingId);
                    if (setting == null) {
                        context.error("No setting called " + settingId + " on " + module.name() + ".");
                        return;
                    }
                    setting.reset();
                    context.info(module.name() + "'s " + setting.id() + " is back to its default.");
                }));
        register(new Command("vclip", "vclip <blocks>", "Moves you up or down through blocks.", context -> {
            meteorport.MeteorGame game = context.game();
            meteorport.game.SelfView self = game == null ? null : game.self();
            if (self == null) {
                context.error("No world is joined.");
                return;
            }
            double blocks;
            try {
                blocks = Double.parseDouble(
                        context.args().isEmpty() ? "" : context.args().get(0));
            } catch (NumberFormatException e) {
                context.error("Blocks is a number, up or down (negative for down).");
                return;
            }
            self.teleport(self.x(), self.y() + blocks, self.z());
            context.info("Clipped " + (blocks >= 0 ? "up" : "down") + " " + Math.abs(blocks) + ".");
        }));
        register(new Command(
                "hclip", "hclip <blocks>", "Moves you horizontally, along the direction you face.", context -> {
                    meteorport.MeteorGame game = context.game();
                    meteorport.game.SelfView self = game == null ? null : game.self();
                    if (self == null) {
                        context.error("No world is joined.");
                        return;
                    }
                    double blocks;
                    try {
                        blocks = Double.parseDouble(
                                context.args().isEmpty() ? "" : context.args().get(0));
                    } catch (NumberFormatException e) {
                        context.error("Blocks is a number, forward or back (negative for back).");
                        return;
                    }
                    double radians = Math.toRadians(self.yaw());
                    self.teleport(
                            self.x() - Math.sin(radians) * blocks, self.y(), self.z() + Math.cos(radians) * blocks);
                    context.info("Clipped " + Math.abs(blocks) + (blocks >= 0 ? " forward." : " back."));
                }));
        register(new Command("dismount", "dismount", "Dismounts what you're riding.", context -> {
            meteorport.MeteorGame game = context.game();
            if (game == null) {
                context.error("No world is joined.");
                return;
            }
            game.dismount();
        }));
        register(new Command("give", "give <item> [amount]", "Puts an item in your hand, creative only.", context -> {
            meteorport.MeteorGame game = context.game();
            meteorport.game.SelfView self = game == null ? null : game.self();
            if (self == null) {
                context.error("No world is joined.");
                return;
            }
            if (context.args().isEmpty()) {
                context.error("Usage: .give <item> [amount]");
                return;
            }
            int amount = 1;
            if (context.args().size() > 1) {
                try {
                    amount = Integer.parseInt(context.args().get(1));
                } catch (NumberFormatException e) {
                    context.error("Amount is a whole number.");
                    return;
                }
            }
            if (!game.giveCreative(context.args().get(0), amount)) {
                context.error("No item called " + context.args().get(0) + ".");
            }
        }));
        register(new Command("wasp", "wasp", "Toggles the elytra-boost module, Meteor's wasp module.", context -> {
            var module = context.system().module("auto-wasp");
            if (module == null) {
                context.error("The wasp module isn't in this build.");
                return;
            }
            module.toggle();
            context.info("Wasp toggled " + (module.isEnabled() ? "on" : "off") + ".");
        }));
        register(new Command("server", "server", "What server you're on.", context -> {
            meteorport.MeteorGame game = context.game();
            meteorport.game.SelfView self = game == null ? null : game.self();
            if (self == null) {
                context.error("No world is joined.");
                return;
            }
            String address = game.serverInfo();
            context.info(
                    address.isEmpty()
                            ? "Single-player."
                            : address + " (" + self.gameMode() + ", " + self.ping() + " ms)");
        }));
        registerBuiltinsPacketTools();
    }

    /** Meteor's Mth.wrapDegrees: an angle wrapped to -180..180. */
    private static float wrapDegrees(float degrees) {
        float wrapped = degrees % 360.0f;
        if (wrapped >= 180.0f) {
            wrapped -= 360.0f;
        }
        if (wrapped < -180.0f) {
            wrapped += 360.0f;
        }
        return wrapped;
    }

    /** The waypoint called {@code name}, or null. */
    private static incari.framework.waypoint.Waypoint findWaypoint(
            incari.framework.waypoint.Waypoints store, String name) {
        for (incari.framework.waypoint.Waypoint waypoint : store.all()) {
            if (waypoint.name().equals(name)) {
                return waypoint;
            }
        }
        return null;
    }

    /**
     * The packet tools' commands (the packet tools round): stateless fabrications and client-side
     * tricks that only need the game facade. The stateful ones - the firewall, the click slot, the
     * pay queue - register from their own modules, which own their state.
     */
    private static void registerBuiltinsPacketTools() {
        register(new Command(
                "click",
                "click <slot> [button] [action] [times]",
                "Fabricates container clicks on the open menu (UI Utils' Fabricate Packet).",
                context -> {
                    if (context.args().isEmpty()) {
                        context.error("Usage: .click <slot> [button] [action] [times]");
                        return;
                    }
                    Integer slot = number(context.args().get(0));
                    if (slot == null) {
                        context.error("Slot must be a number.");
                        return;
                    }
                    int button =
                            context.args().size() > 1 && number(context.args().get(1)) != null
                                    ? number(context.args().get(1))
                                    : 0;
                    String action = context.args().size() > 2 ? context.args().get(2) : "pickup";
                    int times = context.args().size() > 3
                                    && number(context.args().get(3)) != null
                            ? Math.min(100, Math.max(1, number(context.args().get(3))))
                            : 1;
                    MeteorGame game = context.game();
                    if (game == null) {
                        context.error("No world joined.");
                        return;
                    }
                    for (int i = 0; i < times; i++) {
                        if (!game.sendClickSlot(-1, -1, slot, button, action)) {
                            context.error("The menu refused slot " + slot + " or action '" + action + "'.");
                            return;
                        }
                    }
                    context.info("Sent " + times + " click packet(s): slot=" + slot + ", button=" + button + ", action="
                            + action);
                }));
        register(new Command(
                "button", "button <id> [times]", "Fabricates container button clicks on the open menu.", context -> {
                    Integer id = context.args().isEmpty()
                            ? null
                            : number(context.args().get(0));
                    if (id == null) {
                        context.error("Usage: .button <id> [times]");
                        return;
                    }
                    int times = context.args().size() > 1
                                    && number(context.args().get(1)) != null
                            ? Math.min(100, Math.max(1, number(context.args().get(1))))
                            : 1;
                    MeteorGame game = context.game();
                    if (game == null) {
                        context.error("No world joined.");
                        return;
                    }
                    for (int i = 0; i < times; i++) {
                        if (!game.sendButtonClick(id)) {
                            context.error("No container menu is open.");
                            return;
                        }
                    }
                    context.info("Sent " + times + " button packet(s): id=" + id);
                }));
        register(new Command(
                "desync", "desync", "Tells the server the container closed while you keep it open.", context -> {
                    MeteorGame game = context.game();
                    if (game == null || !game.desyncScreen()) {
                        context.error("No container is open to desync from.");
                        return;
                    }
                    context.info("Desynced screen.");
                }));
        register(new Command(
                "savegui",
                "savegui",
                "Closes the GUI without the close packet, keeping the container live.",
                context -> {
                    MeteorGame game = context.game();
                    if (game == null || !game.saveGui()) {
                        context.error("No GUI found to save.");
                        return;
                    }
                    context.info("Saved GUI.");
                }));
        register(new Command("restoregui", "restoregui", "Brings back the GUI the savegui command closed.", context -> {
            MeteorGame game = context.game();
            if (game == null || !game.restoreGui()) {
                context.error("No saved GUI.");
                return;
            }
            context.info("Restored GUI.");
        }));
        register(new Command("ghost", "ghost", "Removes the block you look at, client-side only.", context -> {
            MeteorGame game = context.game();
            if (game == null || !game.ghostDelete()) {
                context.error("No block in reach to remove.");
                return;
            }
            context.info("Placed a ghost: the server still has the block.");
        }));
        register(new Command(
                "replace-block",
                "replace-block <block>",
                "Replaces the block you look at with another, client-side only.",
                context -> {
                    if (context.args().isEmpty()) {
                        context.error("Usage: .replace-block <block id>");
                        return;
                    }
                    MeteorGame game = context.game();
                    if (game == null || !game.ghostReplace(context.args().get(0))) {
                        context.error("No block in reach, or no block called '"
                                + context.args().get(0) + "'.");
                        return;
                    }
                    context.info("Replaced the block with " + context.args().get(0) + " (client-side).");
                }));
        register(new Command("restore-ghosts", "restore-ghosts", "Puts every ghost change back.", context -> {
            MeteorGame game = context.game();
            if (game == null) {
                context.error("No world joined.");
                return;
            }
            int restored = game.ghostRestore();
            context.info(restored == 0 ? "No ghost blocks to restore." : "Restored " + restored + " ghost blocks.");
        }));
        register(new Command(
                "kick",
                "kick <pos|chat>",
                "Sends something the server rejects: invalid positions, or a malformed chat line.",
                context -> {
                    if (context.args().isEmpty()) {
                        context.error("Usage: .kick <pos|chat>");
                        return;
                    }
                    MeteorGame game = context.game();
                    if (game == null) {
                        context.error("No world joined.");
                        return;
                    }
                    String kind = context.args().get(0).toLowerCase(java.util.Locale.ROOT);
                    switch (kind) {
                        case "pos" -> {
                            if (!game.sendInvalidPosition()) {
                                context.error("No connection.");
                                return;
                            }
                            context.info("Sending invalid position packet...");
                        }
                        case "chat" -> {
                            game.sendChatSilently("\u00a70\u00a71\u00a7");
                            context.info("Sending malformed chat packet...");
                        }
                        default -> context.error("Unknown kind '" + kind + "'. Use pos or chat.");
                    }
                }));
        register(new Command("quote", "quote", "Says one of the quotes DupersUnited ships with.", context -> {
            MeteorGame game = context.game();
            if (game == null) {
                context.error("No world joined.");
                return;
            }
            int pick = java.util.concurrent.ThreadLocalRandom.current().nextInt(QUOTES.length);
            game.sendChatSilently(QUOTES[pick]);
        }));
        register(new Command(
                "wait",
                "wait <ms> [command]",
                "Waits, then runs a command or says a line; jobs run one per tick in order.",
                context -> {
                    Integer ms = context.args().isEmpty()
                            ? null
                            : number(context.args().get(0));
                    if (ms == null || ms < 1) {
                        context.error("Usage: .wait <ms> [command]");
                        return;
                    }
                    String rest = join(context.args(), 1);
                    String feedback = meteorport.util.WaitQueue.enqueue(ms, rest.isEmpty() ? null : rest);
                    if (feedback == null) {
                        context.error("The wait didn't parse.");
                        return;
                    }
                    context.info(feedback);
                }));
        register(new Command(
                "dupe", "dupe", "The dupers prank: leaves DonutSMP with the fake dupe-ban screen.", context -> {
                    MeteorGame game = context.game();
                    if (game == null) {
                        context.error("No server joined.");
                        return;
                    }
                    String server = game.serverInfo().toLowerCase(java.util.Locale.ROOT);
                    if (!server.contains("donutsmp.net")) {
                        context.error("You must be on Donut SMP to use this command!");
                        return;
                    }
                    context.info("Larping it up. See you in 13 days.");
                    game.disconnect("""
                            You are temporarily banned for duping.

                            Time Left: 13 day 23 hours 59 minutes

                            Ban ID: #1a507CoV

                            You may be able to appeal this ban on
                            discord.gg/donutsmp

                            """);
                }));
        register(new Command(
                "set-hand",
                "set-hand <item> [amount]",
                "Puts any item in your hand, client-side only; the server still believes its own.",
                context -> {
                    MeteorGame game = context.game();
                    if (context.args().isEmpty() || game == null) {
                        context.error("Usage: .set-hand <item> [amount]");
                        return;
                    }
                    String item = context.args().get(0);
                    int amount = context.args().size() > 1
                            ? Math.max(
                                    1,
                                    Math.min(
                                            99,
                                            number(context.args().get(1)) == null
                                                    ? 1
                                                    : number(context.args().get(1))))
                            : 1;
                    if (game.setHandItem(item, amount)) {
                        context.info("Set your hand to " + amount + "x " + item + " (client-side).");
                    } else {
                        context.error("No item called '" + item + "', or no world joined.");
                    }
                }));
        register(new Command(
                "nbt", "nbt", "Shows the held item's data: the id, the count, and its components.", context -> {
                    MeteorGame game = context.game();
                    if (game == null) {
                        context.error("No world joined.");
                        return;
                    }
                    String data = game.heldItemData();
                    if (data.isEmpty()) {
                        context.error("Hold an item first, can't edit your hand silly!");
                        return;
                    }
                    context.info(data);
                }));
    }

    /**
     * Whether the message is the mod's bare open command: exactly {@code /du}, the call whose
     * answer opens the ClickGUI. The client answers it by opening the meteor menu, where the
     * port's dupers modules live.
     */
    public static boolean isDupersOpen(String message) {
        return message.trim().equals("/du");
    }

    /** The mod's subcommand names that don't match their port command one for one. */
    private static final java.util.Map<String, String> DUPERS_ALIASES = java.util.Map.of(
            "click-slot", "clickslot",
            "keybinds", "binds",
            "replaceblock", "replace-block");

    /**
     * Rewrites the mod's {@code /du <subcommand>} into the port's {@code .<command>}, so a
     * dupers tutorial's exact command runs as written. The mapped names come over directly;
     * {@code module toggle X} becomes {@code toggle X} (the port's toggle takes the module
     * alone). A command the port doesn't ship answers the dispatcher's unknown-command error.
     */
    public static @Nullable String dupersRewrite(@Nullable String message) {
        if (message == null) {
            return null;
        }
        String trimmed = message.trim();
        if (!trimmed.startsWith("/du ") || trimmed.equals("/du")) {
            return null;
        }
        String body = trimmed.substring(4).trim();
        String[] parts = body.isEmpty() ? new String[0] : body.split("\\s+");
        if (parts.length == 0) {
            return null;
        }
        String sub = parts[0].toLowerCase(java.util.Locale.ROOT);
        // The mod's module command carries its verb; the port's toggle is the verb itself.
        if (sub.equals("module") && parts.length >= 3) {
            String verb = parts[1].toLowerCase(java.util.Locale.ROOT);
            String module = parts[2];
            if (verb.equals("toggle")) {
                return PREFIX + "toggle " + module;
            }
            if (verb.equals("enable")) {
                return PREFIX + "toggle " + module + " on";
            }
            if (verb.equals("disable")) {
                return PREFIX + "toggle " + module + " off";
            }
        }
        String mapped = DUPERS_ALIASES.getOrDefault(sub, sub);
        StringBuilder rewritten = new StringBuilder(PREFIX).append(mapped);
        for (int i = 1; i < parts.length; i++) {
            rewritten.append(' ').append(parts[i]);
        }
        return rewritten.toString();
    }

    /** The rest of the arguments from {@code from} on, joined with spaces. */
    private static String join(List<String> args, int from) {
        StringBuilder joined = new StringBuilder();
        for (int i = from; i < args.size(); i++) {
            if (joined.length() > 0) {
                joined.append(' ');
            }
            joined.append(args.get(i));
        }
        return joined.toString();
    }

    /** The argument as a number, or null. */
    private static @Nullable Integer number(String text) {
        try {
            return Integer.parseInt(text.trim());
        } catch (RuntimeException unreadable) {
            return null;
        }
    }

    /** The quotes the quote command picks from, DupersUnited's own list. */
    private static final String[] QUOTES = {
        "Popbob ghost duper\u4eca\u5929\u5f88\u70ed\uff0cNull button dupe\u670d\u52a1\u5668\u5d29\u4e86\uff0c\u975e\u5e38\u5371\u9669\u7684\u60c5\u51b5\u53d1\u751f\u4e86\u3002",
        "MiningDiamondHat crash out\u65b0\u53d1\u73b0\u7684\u6f0f\u6d1e\uff0cTNP woodchest+ dupe\u6d4b\u8bd5\u4e2d\uff0c\u73a9\u5bb6\u90fd\u5f88\u60ca\u8bb6\u3002",
        "bedwars island freeze\u73a9\u5bb6\u62a5\u544a\u95ee\u9898\uff0cthe New Era of Glitching\u9a6c\u4e0a\u4e0a\u7ebf\uff0c\u5927\u5bb6\u90fd\u5728\u5c1d\u8bd5\u3002",
        "SECRET DRAGON EGG DUPER\u975e\u5e38\u5371\u9669\uff0cISLAND FREEZE 2027\u5f71\u54cd\u4e86\u6e38\u620f\u4f53\u9a8c\uff0cskyblock quantum mechanics\u5b8c\u5168\u968f\u673a\u3002",
        "foraging toolkit dupe\u6210\u529f\u8fd0\u884c\uff0cPopbob ghost duper\u4eca\u5929\u53c8\u88ab\u53d1\u73b0\uff0cNull button dupe\u53ef\u80fd\u5931\u6548\u3002",
        "MiningDiamondHat crash out\u5bfc\u81f4\u670d\u52a1\u5668\u5d29\u6e83\uff0cTNP woodchest+ dupe\u8ba9\u73a9\u5bb6\u5f88\u5f00\u5fc3\uff0cbedwars island freeze\u4e5f\u51fa\u73b0\u4e86\u3002",
        "the New Era of Glitching\u6b63\u5728\u8fdb\u884c\uff0cSECRET DRAGON EGG DUPER\u5f15\u8d77\u8f70\u52a8\uff0cISLAND FREEZE 2027\u5f15\u53d1\u8ba8\u8bba\u3002",
        "Popbob ghost duper\u4eca\u5929\u5f88\u70ed\uff0cforaging toolkit dupe\u6d4b\u8bd5\u5b8c\u6210\uff0cskyblock quantum mechanics\u5f00\u59cb\u8fd0\u884c\u3002",
        "Null button dupe\u53c8\u4e00\u6b21\u6210\u529f\uff0cMiningDiamondHat crash out\u8ba9\u5927\u5bb6\u9707\u60ca\uff0cTNP woodchest+ dupe\u6b63\u5728\u88ab\u5c1d\u8bd5\u3002",
        "bedwars island freeze\u6301\u7eed\u5f71\u54cd\uff0cthe New Era of Glitching\u8d8a\u6765\u8d8a\u53d7\u6b22\u8fce\uff0cSECRET DRAGON EGG DUPER\u5f15\u53d1\u6050\u614c\u3002",
        "TraoX_ might be in TROUBLE after finding out his new \u201cglitcher\u201d GF\u2019s brother is a GENIUS LEVEL 5 PNBP GLITCHER\u2026 while he\u2019s \u201conly\u201d a GENIUS LEVEL 4.8 BLOBTOPIAN GLITCHER",
        "#2 ranked GLITCHER Deotime has WARPED to HUB 1 and is actively SEARCHING for the PNBP GUILD LEADER who DUPE MOGGED TraoX_",
        "[\u12de] TimeDeo is visiting Your Island!",
        "@Blendy don't worry 9 seconds is a long time - litten",
        "When is Deo Time?",
        "WE are finding the glitch twin",
        "method of the minute",
        "method of the femtosecond",
        "He was a SERIAL KILLER who bragged about KILLING PEOPLE",
        "REPORTS coming in  that #2 GLITCHlite ExploitGENIC\u2019s aura may not be enough to BOOST TraoX_ and allow his FULL ascension into Force OP. Will the TOP G\u2019s wisdom be enough? Stay TUNED.",
        "I only lasted 9 seconds - blendy",
        "im about to send the fuckin unknown packet without using DPC so i can traox log for the new all gui method and get the bingo pet from konoashi - litten",
        "me when traox says I cant crash server with PACKETS FALSE!",
        "WHEN IS TRAOX - DuperTrooper",
        "[Important] This server will restart soon: Game Update [VIP+] The_Luke_Hero_8: its not a content update",
        "discord.gg/palantir",
        "meow",
        "Don't fuck with me glitcha im sending invalid packets to your router right the fuck now you stupid little glitcher WE are the anti glitchas",
        "I must be on estrogen the way these racks keep growin :money_mouth: :face_with_monocole: - litten",
        "dupertrooper used all my hot water",
        "aaaa im duping it - dupertrooper",
        "this mod has all the sauce",
        "opsec like bedrock we use qubes this dupin shit get cereal",
        "discord.gg/dupes",
        "Reply to blendy dm you fucking nasty glitcher.",
        "You are currently blocked from playing Skyblock! Reason: stop kicking people",
        "[SkyBlock] [MVP] The_Blue_Nik is visiting Your Island!",
        "we dupe n shi - blendy",
        "vinzy is a larp",
        "6'1\" retarded man, yeah i'm talking zman",
        "I just came home with some duped alloys",
        "the ANTIGLITCHA sees all."
    };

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
