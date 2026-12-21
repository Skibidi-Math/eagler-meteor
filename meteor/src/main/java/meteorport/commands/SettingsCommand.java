package meteorport.commands;

import incari.framework.Module;
import incari.framework.ModuleSystem;
import incari.framework.setting.ActionSetting;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.ColorSetting;
import incari.framework.setting.FloatSetting;
import incari.framework.setting.GridSetting;
import incari.framework.setting.IntSetting;
import incari.framework.setting.Key;
import incari.framework.setting.KeySetting;
import incari.framework.setting.Setting;
import incari.framework.setting.SettingVisitor;
import incari.framework.setting.StringSetting;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/**
 * The {@code settings} command, Meteor's {@code SettingCommand} on the port's chat shape: view a
 * module's settings and their values ({@code .settings <module>}), one setting's value
 * ({@code .settings <module> <setting>}), or change it ({@code .settings <module> <setting>
 * <value>}). Values are parsed per setting kind, as the settings screen does: on/off words for
 * booleans, numbers for the ranges, a choice's name, a hex color, a key's name, the rest of the
 * line for text.
 */
public final class SettingsCommand {

    private SettingsCommand() {}

    /** Runs the command with the dispatcher's parsed args. */
    public static void run(Command.Context context) {
        List<String> args = context.args();
        ModuleSystem system = context.system();
        if (args.isEmpty()) {
            context.error("Usage: .settings <module> [setting] [value]");
            return;
        }
        Module module = system.module(args.get(0).toLowerCase(Locale.ROOT));
        if (module == null) {
            context.error("No module called '" + args.get(0) + "'.");
            return;
        }
        if (args.size() == 1) {
            // Meteor's no-value form opens the module's settings screen; the text list answers
            // only where no screen can open (no world, the menu's chat-less shell).
            meteorport.MeteorGame game = context.game();
            if (game != null && game.openModuleSettings(module.id())) {
                return;
            }
            context.info(module.name() + "'s settings:");
            for (Setting<?> setting : module.settings()) {
                if (setting.isVisible()) {
                    context.info("  " + setting.id() + " = " + valueOf(setting));
                }
            }
            return;
        }
        Setting<?> setting = module.settings().get(args.get(1).toLowerCase(Locale.ROOT));
        if (setting == null) {
            context.error("No setting called '" + args.get(1) + "' on " + module.name() + ".");
            return;
        }
        if (args.size() == 2) {
            context.info(module.name() + "'s " + setting.id() + " is " + valueOf(setting) + ".");
            return;
        }
        String value = String.join(" ", args.subList(2, args.size()));
        String error = set(setting, value);
        if (error != null) {
            context.error(error);
        } else {
            context.info(module.name() + "'s " + setting.id() + " changed to " + valueOf(setting) + ".");
        }
    }

    /** The setting's value as the player reads it: one line per kind, like the settings screen. */
    public static String valueOf(Setting<?> setting) {
        return setting.accept(READ);
    }

    private static final SettingVisitor<String> READ = new SettingVisitor<>() {
        @Override
        public String visit(BooleanSetting setting) {
            return setting.get() ? "true" : "false";
        }

        @Override
        public String visit(IntSetting setting) {
            return setting.format(setting.get());
        }

        @Override
        public String visit(FloatSetting setting) {
            return setting.format(setting.get());
        }

        @Override
        public String visit(ChoiceSetting<?> setting) {
            return setting.label();
        }

        @Override
        public String visit(ColorSetting setting) {
            return String.format(Locale.ROOT, "#%06x", setting.get() & 0xFFFFFF);
        }

        @Override
        public String visit(KeySetting setting) {
            return setting.get().equals(Key.NONE) ? "none" : setting.get().encode();
        }

        @Override
        public String visit(ActionSetting setting) {
            return setting.label();
        }

        @Override
        public String visit(GridSetting setting) {
            return "a " + setting.size() + "x" + setting.size() + " grid";
        }

        @Override
        public String visit(StringSetting setting) {
            return setting.get().isEmpty() ? "(empty)" : setting.get();
        }
    };

    /**
     * Sets {@code setting} from the text the player typed, parsing per kind. Returns an error
     * message, or null when it took.
     */
    public static @Nullable String set(Setting<?> setting, String value) {
        return setting.accept(new SettingVisitor<@Nullable String>() {
            @Override
            public String visit(BooleanSetting s) {
                String word = value.toLowerCase(Locale.ROOT);
                if (word.equals("true") || word.equals("on") || word.equals("yes") || word.equals("1")) {
                    s.set(true);
                    return null;
                }
                if (word.equals("false") || word.equals("off") || word.equals("no") || word.equals("0")) {
                    s.set(false);
                    return null;
                }
                return "'" + value + "' isn't true or false.";
            }

            @Override
            public String visit(IntSetting s) {
                int parsed;
                try {
                    parsed = Integer.parseInt(value.trim());
                } catch (NumberFormatException e) {
                    return "'" + value + "' isn't a whole number (" + s.min() + " to " + s.max() + ").";
                }
                if (parsed < s.min() || parsed > s.max()) {
                    return "The value is " + s.min() + " to " + s.max() + ".";
                }
                s.set(parsed);
                return null;
            }

            @Override
            public String visit(FloatSetting s) {
                float parsed;
                try {
                    parsed = Float.parseFloat(value.trim());
                } catch (NumberFormatException e) {
                    return "'" + value + "' isn't a number (" + s.min() + " to " + s.max() + ").";
                }
                if (parsed < s.min() || parsed > s.max()) {
                    return "The value is " + s.min() + " to " + s.max() + ".";
                }
                s.set(parsed);
                return null;
            }

            @Override
            public String visit(ChoiceSetting<?> s) {
                String want = value.trim().toLowerCase(Locale.ROOT);
                for (Object choice : s.values()) {
                    if (choiceLabel(s, choice).toLowerCase(Locale.ROOT).equals(want)
                            || String.valueOf(choice).toLowerCase(Locale.ROOT).equals(want)) {
                        setChoice(s, choice);
                        return null;
                    }
                }
                return "'" + value + "' isn't one of: "
                        + String.join(
                                ", ",
                                s.values().stream()
                                        .map(SettingsCommand::choiceName)
                                        .toList()) + ".";
            }

            @Override
            public String visit(ColorSetting s) {
                String hex = value.trim();
                if (hex.startsWith("#")) {
                    hex = hex.substring(1);
                } else if (hex.startsWith("0x")) {
                    hex = hex.substring(2);
                }
                try {
                    s.set(Integer.parseInt(hex, 16));
                    return null;
                } catch (NumberFormatException e) {
                    return "'" + value + "' isn't a hex color like 0x7ab8ff.";
                }
            }

            @Override
            public String visit(KeySetting s) {
                Key key = Key.decode(value.trim());
                if (key == null) {
                    return "Unknown key '" + value + "'.";
                }
                s.set(key);
                return null;
            }

            @Override
            public String visit(ActionSetting s) {
                s.run();
                return null;
            }

            @Override
            public String visit(GridSetting s) {
                return "The grid is edited on the settings screen, not by a command.";
            }

            @Override
            public String visit(StringSetting s) {
                s.set(value);
                return null;
            }
        });
    }

    private static String choiceName(Object choice) {
        return String.valueOf(choice);
    }

    /** A choice's display name, read through the wildcard. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static String choiceLabel(ChoiceSetting<?> setting, Object choice) {
        return ((ChoiceSetting) setting).label((Enum) choice);
    }

    /** Takes a choice, written through the wildcard. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void setChoice(ChoiceSetting<?> setting, Object choice) {
        ((ChoiceSetting) setting).set((Enum) choice);
    }
}
