package meteorport.features.betterchat;

import incari.framework.event.ChatEvent;
import incari.framework.event.Events;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import incari.framework.setting.StringSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Better Chat: cleans up and rewrites chat on your client.
 *
 * <p>What the port carries today, on the rewrite events the framework provides: anti-spam
 * (duplicate messages inside the depth window are cancelled), timestamps (the client's clock
 * prepended to received messages), prefix and suffix on your own messages, the annoy casing on
 * your outgoing messages, and coordinates protection (an outgoing message that looks like it
 * carries coordinates is cancelled with a warning, Meteor's behavior).
 *
 * <p>Known gaps against Meteor 1:1: fancy chat (small-caps glyphs need a glyph rewrite in the
 * chat renderer, not just a string swap), player heads and hover/click events (the chat line
 * API is richer than {@code ChatEvent}'s text), and keep history across disconnects - all
 * render-layer or facade work with no tracked hook behind them. Anti-spam hides rather
 * than appends counters.
 */
public final class BetterChat extends MeteorModule {

    private final BooleanSetting annoy =
            settings().bool("annoy", "Annoy", false).describedAs("Makes your messages aNnOyInG.");
    private final BooleanSetting timestamps = settings()
            .bool("timestamps", "Timestamps", false)
            .describedAs("Prepends the client's time to received messages.");
    private final BooleanSetting antiSpam = settings()
            .bool("anti-spam", "Anti spam", true)
            .describedAs("Hides duplicate received messages inside the depth window.");
    private final IntSetting antiSpamDepth = settings()
            .integer("depth", "Depth", 1, 100, 20)
            .describedAs("How many recent messages duplicates are hidden within.")
            .visibleWhen(antiSpam::get);
    private final BooleanSetting coordsProtection = settings()
            .bool("coords-protection", "Coords protection", true)
            .describedAs("Blocks your own messages that look like they carry coordinates.");
    private final StringSetting prefix = settings()
            .add(new StringSetting("prefix", "Prefix", ""))
            .describedAs("Text prepended to your messages; empty for none.");
    private final StringSetting suffix = settings()
            .add(new StringSetting("suffix", "Suffix", ""))
            .describedAs("Text appended to your messages; empty for none.");

    private final String[] recent = new String[64];
    private int recentCount;
    private int recentNext;

    public BetterChat() {
        super("betterchat", "Better Chat", "Cleans up and rewrites chat on your client.", MeteorCategory.MISC);
        on(Events.CHAT_RECEIVE, this::onReceive);
        on(Events.CHAT_SEND, this::onSend);
    }

    private void onReceive(ChatEvent event) {
        if (antiSpam.get() && isDuplicate(event.message())) {
            event.cancel();
            return;
        }
        if (timestamps.get()) {
            event.setMessage("[" + clock() + "] " + event.message());
        }
    }

    private void onSend(ChatEvent event) {
        String message = event.message();
        if (coordsProtection.get() && looksLikeCoordinates(message)) {
            event.cancel();
            warning("Message looks like it carries coordinates and wasn't sent.");
            return;
        }
        if (annoy.get()) {
            message = annoyCase(message);
        }
        if (!prefix.get().isEmpty() || !suffix.get().isEmpty()) {
            message = prefix.get() + message + suffix.get();
        }
        if (!message.equals(event.message())) {
            event.setMessage(message);
        }
    }

    private boolean isDuplicate(String message) {
        // Only the depth window counts as recent, Meteor's anti-spam semantics.
        int depth = Math.min(antiSpamDepth.get(), recentCount);
        for (int i = 0; i < depth; i++) {
            int index = (recentNext - 1 - i + recent.length * 2) % recent.length;
            if (recent[index].equals(message)) {
                return true;
            }
        }
        recent[recentNext] = message;
        recentNext = (recentNext + 1) % recent.length;
        recentCount = Math.min(recentCount + 1, recent.length);
        return false;
    }

    private String clock() {
        long minutes = (System.currentTimeMillis() / 60000) % 1440;
        return String.format("%02d:%02d", minutes / 60, minutes % 60);
    }

    /**
     * Meteor's coordinate detector: three number runs, or two long ones (three number runs also
     * catches "12:34:56" and "2 3 5"; the long-pair arm is what really says coordinates).
     */
    private boolean looksLikeCoordinates(String message) {
        int numbers = 0;
        int longNumbers = 0;
        int runLength = 0;
        for (int i = 0; i < message.length(); i++) {
            char c = message.charAt(i);
            boolean digit = (c >= '0' && c <= '9') || c == '-';
            if (digit) {
                runLength++;
            } else {
                if (runLength > 0) {
                    numbers++;
                    if (runLength >= 3) {
                        longNumbers++;
                    }
                }
                runLength = 0;
            }
        }
        if (runLength > 0) {
            numbers++;
            if (runLength >= 3) {
                longNumbers++;
            }
        }
        return numbers >= 3 || longNumbers >= 2;
    }

    private String annoyCase(String message) {
        char[] chars = message.toCharArray();
        for (int i = 0; i < chars.length; i++) {
            chars[i] = i % 2 == 0 ? Character.toUpperCase(chars[i]) : Character.toLowerCase(chars[i]);
        }
        return new String(chars);
    }
}
