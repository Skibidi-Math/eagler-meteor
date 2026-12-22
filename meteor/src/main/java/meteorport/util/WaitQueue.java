package meteorport.util;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import meteorport.MeteorGame;
import org.jspecify.annotations.Nullable;

/**
 * The wait command's queue, DupersUnited's {@code /du wait}: jobs line up first in first out and
 * one runs per tick - a plain pause, or a pause then a command or a chat line. {@link
 * #enqueue} parses and enqueues, the host module (CommandHost) drains one per tick through
 * {@link #tick(MeteorGame)}.
 */
public final class WaitQueue {

    private WaitQueue() {}

    /** One waiting job: when it fires, what it sends (null = a plain wait), and what was typed. */
    private record Job(long dueMs, @Nullable String command) {}

    private static final ArrayDeque<Job> JOBS = new ArrayDeque<>();

    /**
     * Parses a wait: {@code ms} at least 1 (ticks are {@code max(1, ms/50)}, the mod's math),
     * and an optional rest that runs when it fires - a leading {@code /} sends a command,
     * anything else goes out as chat. Returns the feedback line the player sees, or null with
     * {@code feedback} filled for an error.
     */
    public static @Nullable String enqueue(int ms, @Nullable String command) {
        if (ms < 1) {
            return null;
        }
        long ticks = Math.max(1, ms / 50);
        long due = System.currentTimeMillis() + ms;
        if (command == null) {
            JOBS.add(new Job(due, null));
            return "Waiting " + ms + "ms (" + ticks + " ticks)...";
        }
        JOBS.add(new Job(due, command));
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

    /** Runs the jobs due now, one per tick in order, through the game. */
    public static void tick(MeteorGame game) {
        if (JOBS.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        List<Job> fired = new ArrayList<>();
        for (Job job : JOBS) {
            if (job.dueMs() > now) {
                break;
            }
            fired.add(job);
        }
        for (Job job : fired) {
            JOBS.poll();
            String command = job.command();
            if (command != null) {
                // Through the normal gate: a queued .command runs the port's own CLI, a /command
                // or a line goes to the server as chat.
                game.sendChat(command);
            }
        }
        if (!fired.isEmpty()) {
            game.chatLine(
                    "Wait",
                    fired.size() == 1 && fired.get(0).command() == null
                            ? "Done waiting!"
                            : "Ran " + fired.size() + " waiting job(s).");
        }
    }
}
