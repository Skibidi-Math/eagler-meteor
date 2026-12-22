package meteorport.util;

import java.util.ArrayDeque;
import meteorport.MeteorGame;
import org.jspecify.annotations.Nullable;

/**
 * The wait command's queue, DupersUnited's {@code /du wait}: jobs line up first in first out and
 * the queue's head is the only job whose clock runs - when it fires, the next one starts
 * counting. {@link #enqueue} parses and enqueues, the host module (CommandHost) fires at most
 * one per tick through {@link #tick(MeteorGame)}.
 */
public final class WaitQueue {

    private WaitQueue() {}

    /** One waiting job: how many ticks still to wait, and what it sends (null = a plain wait). */
    private record Job(int ticksRemaining, @Nullable String command) {}

    private static final ArrayDeque<Job> JOBS = new ArrayDeque<>();

    /**
     * Parses a wait: {@code ms} at least 1 (ticks are {@code max(1, ms/50)}, the mod's math),
     * and an optional rest that runs when it fires - a leading {@code /} sends a command,
     * anything else goes out as chat. Returns the feedback line the player sees, or null when
     * the wait didn't parse.
     */
    public static @Nullable String enqueue(int ms, @Nullable String command) {
        if (ms < 1) {
            return null;
        }
        int ticks = Math.max(1, ms / 50);
        if (command == null) {
            JOBS.add(new Job(ticks, null));
            return "Waiting " + ms + "ms (" + ticks + " ticks)...";
        }
        JOBS.add(new Job(ticks, command));
        return command.startsWith("/")
                ? "Waiting " + ms + "ms " + ticks + " tick(s)... then running: " + command
                : "Waiting " + ms + "ms " + ticks + " tick(s)... then saying: " + command;
    }

    /** How many jobs are queued. */
    public static int pending() {
        return JOBS.size();
    }

    /** Forgets every queued job (a world leave does this: the mod clears on disconnect). */
    public static void clear() {
        JOBS.clear();
    }

    /**
     * The queue's tick, the mod's own drain: only the head counts down, at most one job fires
     * per tick, and a plain wait says "Done waiting!" when it goes.
     */
    public static void tick(MeteorGame game) {
        if (JOBS.isEmpty()) {
            return;
        }
        Job head = JOBS.peek();
        // The head is the only clock running: a later job's wait doesn't start until this one
        // fires, the mod's strict FIFO.
        if (head.ticksRemaining() > 1) {
            JOBS.poll();
            JOBS.addFirst(new Job(head.ticksRemaining() - 1, head.command()));
            return;
        }
        JOBS.poll();
        String command = head.command();
        if (command != null) {
            // Through the normal gate: a queued .command runs the port's own CLI, a /command
            // or a line goes to the server as chat.
            game.sendChat(command);
        }
        game.chatLine("Wait", command == null ? "Done waiting!" : "Ran " + command);
    }
}
