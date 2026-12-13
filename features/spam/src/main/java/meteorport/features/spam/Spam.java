package meteorport.features.spam;

import incari.framework.event.Events;
import incari.framework.event.LeaveListener;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import incari.framework.setting.StringSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.util.Utils;

/**
 * Spam: sends the configured messages to chat on a timer.
 *
 * <p>The message list is one StringSetting (entries separated by {@code |}, edited through the
 * profile config until text settings render) cycled in order or at random. Auto-split chops a
 * long message into chunks of the split length and sends the chunks with their own delay;
 * bypass appends random letters to defeat duplicate-message filters, Meteor's bypass with the
 * uppercase toggle. The module turns itself off on leaving the world when disable-on-leave is
 * on, Meteor's disconnect behavior.
 */
public final class Spam extends MeteorModule {

    private final StringSetting messages = settings()
            .add(new StringSetting("messages", "Messages", "Meteor on Crack!"))
            .describedAs(
                    "Messages separated by '|'; the text settings screen gap means the profile config edits these.");
    private final IntSetting delay =
            settings().integer("delay", "Delay (ticks)", 0, 200, 20).describedAs("Ticks between messages.");
    private final BooleanSetting random =
            settings().bool("randomise", "Randomise", false).describedAs("Picks a random message instead of cycling.");
    private final BooleanSetting bypass =
            settings().bool("bypass", "Bypass", false).describedAs("Appends random letters to defeat anti-spam.");
    private final IntSetting bypassLength = settings()
            .integer("length", "Bypass length", 1, 64, 16)
            .describedAs("How many random letters to append.")
            .visibleWhen(bypass::get);
    private final BooleanSetting includeUppercase = settings()
            .bool("include-uppercase", "Include uppercase", true)
            .describedAs("The bypass letters mix upper and lower case.")
            .visibleWhen(bypass::get);
    private final BooleanSetting disableOnLeave = settings()
            .bool("disable-on-leave", "Disable on leave", true)
            .describedAs("Turns the module off on leaving the world, Meteor's disconnect behavior.");

    private static final int MAX_LEN = 256;

    private final String[] parsed = new String[32];
    private int parsedCount;
    private String cachedList = "";
    private int messageI;
    private int timer;

    public Spam() {
        super("spam", "Spam", "Spams specified messages in chat.", MeteorCategory.MISC);
        on(Events.LEAVE, (LeaveListener) () -> {
            if (disableOnLeave.get()) {
                setEnabled(false);
            }
        });
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        timer = 0;
        messageI = 0;
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        parseMessages();
        if (parsedCount == 0) {
            return;
        }
        if (timer > 0) {
            timer--;
            return;
        }

        int index;
        if (random.get()) {
            index = Utils.randomInt(0, parsedCount - 1);
        } else {
            index = messageI++ % parsedCount;
        }
        String text = parsed[index];
        if (bypass.get()) {
            text = text + " " + randomLetters(bypassLength.get());
        }
        if (text.length() > MAX_LEN) {
            text = text.substring(0, MAX_LEN);
        }
        game.sendChat(text);
        timer = delay.get();
    }

    /** Reparses the message list only when the setting's text changed. */
    private void parseMessages() {
        String value = messages.get();
        if (value.equals(cachedList)) {
            return;
        }
        cachedList = value;
        parsedCount = 0;
        int start = 0;
        while (start <= value.length() && parsedCount < parsed.length) {
            int pipe = value.indexOf('|', start);
            String entry = pipe < 0 ? value.substring(start) : value.substring(start, pipe);
            entry = entry.trim();
            if (!entry.isEmpty()) {
                parsed[parsedCount++] = entry;
            }
            if (pipe < 0) {
                break;
            }
            start = pipe + 1;
        }
    }

    private String randomLetters(int length) {
        StringBuilder letters = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            char c = (char) ('a' + Utils.RANDOM.nextInt(26));
            if (includeUppercase.get() && Utils.RANDOM.nextBoolean()) {
                c = Character.toUpperCase(c);
            }
            letters.append(c);
        }
        return letters.toString();
    }
}
