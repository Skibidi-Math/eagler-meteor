package incari.client;

import net.minecraft.client.KeyMapping;

/**
 * Incari's key mappings, added to the game's list by one hook in {@code Options} so they show in
 * the controls screen and are saved with the rest.
 *
 * <p>The game translates a key mapping's name itself, from Incari's language files too (each name
 * is marked {@code // lang} for them), and an English name is its own fallback. A name is also the key's line in
 * {@code options.txt} ({@code key_<name>:<key>}), which the game splits at the first colon, so a
 * name must have none: with one, the bind was read back as an unknown option on every start and
 * went back to its default.
 */
public final class IncariKeys {

    /** Voice chat: held to talk. B, as in Eagler's clients. */
    public static final KeyMapping PUSH_TO_TALK =
            new KeyMapping("Voice - Push to Talk", 5, KeyMapping.Category.MULTIPLAYER); // lang

    /**
     * The profiler overlay, on and off. F9: the game leaves it free, and browsers don't take
     * it for themselves.
     */
    public static final KeyMapping PROFILER_OVERLAY =
            new KeyMapping("Profiler Overlay", 66, KeyMapping.Category.DEBUG); // lang

    /**
     * The incari menu — the client's own modules. Enter; the game leaves it free, and browsers
     * don't take it while playing. The meteor menu is {@link #METEOR_MENU}. Modules' own binds
     * aren't here: they're in each module's settings and its profile ({@code GameKeys}).
     */
    public static final KeyMapping MODULE_MENU =
            new KeyMapping("Incari - Modules", 40, KeyMapping.Category.MISC); // lang

    /**
     * The meteor menu — the Meteor port's modules, Meteor's ClickGUI. Right Shift, as in Meteor
     * itself; the game leaves it free. The incari menu is {@link #MODULE_MENU}.
     */
    public static final KeyMapping METEOR_MENU =
            new KeyMapping("Meteor - Modules", 229, KeyMapping.Category.MISC); // lang

    /**
     * The dupers menu — the same meteor menu, opened the way DupersUnited's own ClickGUI opens:
     * K, the mod's default key, so its tutorials' "press K" lands here (the mod's keybind is a
     * KeyMapping named "Click GUI"). The game leaves it free.
     */
    public static final KeyMapping DUPERS_MENU =
            new KeyMapping("Dupers - Click GUI", 14, KeyMapping.Category.MISC); // lang

    /**
     * Chat opened pre-filled with the command prefix, Meteor's open-commands key (its
     * {@code OPEN_COMMANDS}): the message goes out as chat, where the command gate catches it.
     * Period; the game leaves it free.
     */
    public static final KeyMapping COMMAND_CHAT =
            new KeyMapping("Incari - Command Chat", 55, KeyMapping.Category.MISC); // lang

    /**
     * The emote wheel (ADR 0061), held open. G: the game leaves it free, and B is push to talk's.
     */
    public static final KeyMapping EMOTE_WHEEL =
            new KeyMapping("Incari - Emote Wheel", 10, KeyMapping.Category.MISC); // lang

    /**
     * The screen recorder, on and off (ADR 0062; the browser only). F8: the game leaves it free, and
     * Chrome takes F6 and F7 for itself.
     */
    public static final KeyMapping RECORD_SCREEN =
            new KeyMapping("Incari - Record Screen", 65, KeyMapping.Category.MISC); // lang

    /** Every Incari key mapping, as a new array for the game's list. */
    public static KeyMapping[] all() {
        return new KeyMapping[] {
            PUSH_TO_TALK,
            PROFILER_OVERLAY,
            MODULE_MENU,
            METEOR_MENU,
            DUPERS_MENU,
            COMMAND_CHAT,
            EMOTE_WHEEL,
            RECORD_SCREEN
        };
    }

    private IncariKeys() {}
}
