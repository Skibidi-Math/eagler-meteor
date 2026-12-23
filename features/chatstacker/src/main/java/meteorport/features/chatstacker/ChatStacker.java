package meteorport.features.chatstacker;

import incari.framework.event.ChatEvent;
import incari.framework.event.ChatListener;
import incari.framework.event.Events;
import java.util.ArrayDeque;
import java.util.Deque;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Chat Stacker: stacks multiple of the same chat into 1 line, DupersUnited's ChatStacker.
 *
 * <p>The mod's mixin watches the chat display queue: a line whose text repeats within the last
 * dozen display lines removes the older copy and shows the line once with a grey count. The port
 * watches the incoming messages instead ({@link Events#CHAT_RECEIVE}), the hook the adapter has:
 * a repeat inside the recency window is cancelled, so the line shows once. Blank lines dedupe the
 * same way, separator lines ({@code -, =, +, *, _, ~} runs) pass through untouched, both the
 * mod's rules.
 *
 * <p>Known gap against the mod 1:1: the grey {@code (n)} count and the removal of the older copy
 * need a hook into the chat's display history (PATCHES, the backlog), so the port keeps the first
 * copy and drops the repeats without the badge. The stacking itself &mdash; one line, not many
 * &mdash; is the same.
 */
public final class ChatStacker extends MeteorModule {

    /** How many recent messages a repeat may sit in, the mod's display-line window. */
    static final int RECENCY_LINES = 12;

    private final Deque<String> recent = new ArrayDeque<>(RECENCY_LINES);

    /** The last line was blank: a second blank line drops (the mod's blank dedupe). */
    private boolean lastWasBlank;

    public ChatStacker() {
        super("chatstacker", "Chat Stacker", "Stacks multiple of the same chat into 1 line.", MeteorCategory.MISC);
        on(Events.CHAT_RECEIVE, (ChatListener) this::onChat);
    }

    @Override
    protected void onDisable() {
        recent.clear();
        lastWasBlank = false;
    }

    void onChat(ChatEvent chat) {
        String plain = chat.message() == null ? "" : chat.message().strip();
        if (plain.matches("[\\-=+*_~]+")) {
            // A separator run: the mod leaves these alone.
            remember(plain);
            lastWasBlank = false;
            return;
        }
        if (plain.isEmpty()) {
            // A blank line: the mod wipes duplicate blanks.
            remember("");
            if (lastWasBlank) {
                chat.cancel();
                return;
            }
            lastWasBlank = true;
            return;
        }
        lastWasBlank = false;
        if (recent.contains(plain)) {
            chat.cancel();
            return;
        }
        remember(plain);
    }

    /** Keeps the message in the recency window, dropping the oldest past it. */
    private void remember(String message) {
        while (recent.size() >= RECENCY_LINES) {
            recent.pollFirst();
        }
        recent.addLast(message);
    }
}
