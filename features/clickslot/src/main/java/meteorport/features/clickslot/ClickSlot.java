package meteorport.features.clickslot;

import incari.framework.event.Events;
import incari.framework.event.JoinListener;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.StringSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import org.jspecify.annotations.Nullable;

/**
 * ClickSlot: clicks one container slot over and over, DupersUnited's ClickSlot module.
 *
 * <p>Every {@code delay} milliseconds it sends one bare left-click pickup on {@code slot} of
 * the container you have open (your inventory when none is), the packet a real pickup click
 * carries and nothing more, for {@code count} clicks. {@code loop} restarts the count each
 * time it runs out instead of turning the module off. The slot is clamped into the container's
 * range - a slot past it turns the module off the way a menu change does, with the same
 * "Finished clicking." line.
 */
public final class ClickSlot extends MeteorModule {

    /** The widest slot index a click may name: the player inventory's slots (0..90 by the game's rule). */
    static final int MAX_SLOT = 90;

    private static final String DEFAULT_SLOT = "0";
    private static final String DEFAULT_COUNT = "1";
    private static final String DEFAULT_DELAY = "50";

    private final StringSetting slotSetting = settings()
            .add(new StringSetting("slot", "Slot", DEFAULT_SLOT))
            .describedAs("The container slot to click, 0 to 90.");
    private final StringSetting countSetting = settings()
            .add(new StringSetting("count", "Count", DEFAULT_COUNT))
            .describedAs("How many clicks before it stops, or loops.");
    private final StringSetting delaySetting = settings()
            .add(new StringSetting("delay", "Delay (ms)", DEFAULT_DELAY))
            .describedAs("The pause between clicks, in milliseconds.");
    private final BooleanSetting loop = settings()
            .add(new BooleanSetting("loop", "Loop", false))
            .describedAs("Start the count over instead of turning off.");

    private int clicksRemaining;
    private long nextClickAtMs;
    private int slot;

    public ClickSlot() {
        super("clickslot", "ClickSlot", "Clicks one container slot over and over.", MeteorCategory.PACKET);
        tickEveryTick();
        meteorport.commands.Commands.register(new meteorport.commands.Command(
                "clickslot",
                "clickslot <slot> <count> <delayMs>",
                "Starts the ClickSlot module on a slot (DupersUnited's click-slot).",
                this::onCommand));
        on(Events.JOIN, (JoinListener) server -> turnOff());
    }

    /** Clicks left over are not resumed on the next join. */
    private void turnOff() {
        if (isEnabled()) {
            toggle();
        }
    }

    /** The .clickslot command: read the three numbers, set the settings, turn the module on. */
    private void onCommand(meteorport.commands.Command.Context context) {
        if (context.args().size() < 3) {
            context.error("Usage: .clickslot <slot> <count> <delayMs>");
            return;
        }
        Integer slot = read(context.args().get(0), 0, MAX_SLOT);
        Integer count = read(context.args().get(1), 1, 10_000);
        Integer delayMs = read(context.args().get(2), 0, 10_000);
        if (slot == null || count == null || delayMs == null) {
            context.error("The three arguments must be numbers.");
            return;
        }
        slotSetting.set(String.valueOf(slot));
        countSetting.set(String.valueOf(count));
        delaySetting.set(String.valueOf(delayMs));
        if (isEnabled()) {
            // Already running: the mod's start() restarts fresh, without turning off first
            // (an off would print "Finished clicking." for a run that isn't finished).
            clicksRemaining = count;
            nextClickAtMs = 0;
            context.info("Clicking slot " + slot + " (x" + count + ")");
        } else {
            // onEnable prints the same line.
            toggle();
        }
    }

    /** An argument read and clamped, or null when it isn't a number. */
    private static @Nullable Integer read(String text, int min, int max) {
        try {
            return Math.min(max, Math.max(min, Integer.parseInt(text.trim())));
        } catch (RuntimeException unreadable) {
            return null;
        }
    }

    @Override
    protected void onEnable() {
        clicksRemaining = parsedCount();
        nextClickAtMs = 0;
        info("Clicking slot " + parsedSlot() + " (x" + clicksRemaining + ")");
    }

    @Override
    protected void onDisable() {
        clicksRemaining = 0;
        info("Finished clicking.");
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            // No connection to click on: the mod disables in the same spot.
            toggle();
            return;
        }
        if (game.self() == null) {
            // The world is still coming up: wait for it, like the mod does.
            return;
        }
        // The settings are read every click, the mod's own shape: a setting edit mid-run
        // applies without a re-enable, and only the slot is clamped.
        slot = parsedSlot();
        if (clicksRemaining <= 0) {
            int count = parsedCount();
            if (loop.get()) {
                // The mod's loop: restart the count; a count of 0 loops as "click forever"
                // (it resets then clicks, every tick).
                clicksRemaining = count;
            } else {
                // A count of 0 reads as done: the mod's zero-count disables on its first tick.
                toggle();
                return;
            }
        }
        long now = System.currentTimeMillis();
        if (now < nextClickAtMs) {
            return;
        }
        if (!game.sendClickSlot(-1, -1, slot, 0, "pickup")) {
            // No menu, or the slot is past what it holds: the clicks have nowhere to land.
            toggle();
            return;
        }
        clicksRemaining--;
        nextClickAtMs = now + parsedDelay();
    }

    /** The slot setting read as a number and clamped into the container range, 0 when unreadable. */
    static int clampSlot(String text, String fallback) {
        return Math.min(MAX_SLOT, Math.max(0, parseInt(text, fallback, 0, MAX_SLOT)));
    }

    /** The setting read as a number between {@code min} and {@code max}, the fallback's when unreadable. */
    static int parseInt(String text, String fallback, int min, int max) {
        int value;
        try {
            value = Integer.parseInt(text.trim());
        } catch (RuntimeException unreadable) {
            try {
                value = Integer.parseInt(fallback.trim());
            } catch (RuntimeException unreadableFallback) {
                value = min;
            }
        }
        return Math.min(max, Math.max(min, value));
    }

    /** The slot as the module reads it this click: clamped 0-90, 0 when unreadable. */
    private int parsedSlot() {
        return clampSlot(slotSetting.get(), DEFAULT_SLOT);
    }

    /** The count as the module reads it this run: unclamped like the mod's own parse, 1 when unreadable. */
    private int parsedCount() {
        String text = countSetting.get().trim();
        try {
            return Integer.parseInt(text);
        } catch (RuntimeException unreadable) {
            return Integer.parseInt(DEFAULT_COUNT);
        }
    }

    /** The delay as the module reads it this click: unclamped milliseconds, 50 when unreadable. */
    private long parsedDelay() {
        String text = delaySetting.get().trim();
        try {
            return Long.parseLong(text);
        } catch (RuntimeException unreadable) {
            return Long.parseLong(DEFAULT_DELAY);
        }
    }

    /** The slot the module clicks, for the module list. */
    public int slot() {
        return slot;
    }

    /** The clicks still to send, for the module list. */
    public @Nullable Integer remaining() {
        return clicksRemaining;
    }
}
