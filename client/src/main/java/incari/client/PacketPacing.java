package incari.client;

import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.network.PacketProcessor;

/**
 * Packets handled a frame's share at a time (ADR 0084). The game handles every packet that came in
 * since the last frame at the start of the next, however many there are. Chunks come from the server
 * in batches, so on a slow machine one frame in a few takes them all: in the fly-through's profile
 * the slowest 1% of frames spent a third of their time loading and dropping chunks. A frame just past
 * the display's interval stays on screen for two of them.
 *
 * <p>Here a frame handles packets for {@link #BUDGET_NANOS} and leaves the rest, in order, for the
 * next frame. Each frame in a row that leaves packets gets {@link #CATCH_UP_NANOS} more, up to
 * {@link #MAX_BUDGET_NANOS}, so a backlog drains. At least one packet is handled each frame. A
 * packet left for the next frame is handled a frame later, as it is when it comes in just after a
 * frame starts; that frame would have been late by as much anyway. Nothing is reordered or dropped.
 *
 * <p>Only in a world: while the world loads (no level yet, or its loading screen) every packet is
 * handled at once, as the game does, so joining isn't slowed. The server's chunk rate doesn't
 * change: the client works it out from when a batch's first and last packets reach the network
 * thread, which handles them itself.
 *
 * <p>Off unless the page turns it on ({@code ?packets=game} leaves it off, to compare); the desktop
 * handles them the game's way. Game thread.
 */
public final class PacketPacing {

    /** A frame's time for packets before the rest wait for the next frame. */
    static final long BUDGET_NANOS = 4_000_000L;

    /** More time for each frame in a row that left packets waiting. */
    static final long CATCH_UP_NANOS = 2_000_000L;

    /** The most time a frame gives packets while a backlog drains. */
    static final long MAX_BUDGET_NANOS = 16_000_000L;

    private static boolean enabled;

    /** The clock (tests set their own). */
    static LongSupplier clock = System::nanoTime;

    /** Frames in a row that left packets for the next. */
    private static int behind;

    private static long frameStart;
    private static long budget;
    private static int handled;

    private static final BooleanSupplier SPENT = PacketPacing::spent;

    private PacketPacing() {}

    public static void setEnabled(boolean on) {
        enabled = on;
        behind = 0;
    }

    /**
     * Hook ({@code Minecraft.runTick}, in place of {@code packetProcessor.processQueuedPackets()}):
     * handles this frame's share of the packets queued for the game thread.
     */
    public static void process(Minecraft minecraft, PacketProcessor processor) {
        if (!enabled || minecraft.level == null || minecraft.gui.screen() instanceof LevelLoadingScreen) {
            behind = 0;
            processor.processQueuedPackets();
            return;
        }
        handleShare(processor);
    }

    /** Handles packets until the frame's share is spent; true if some were left for the next frame. */
    static boolean handleShare(PacketProcessor processor) {
        frameStart = clock.getAsLong();
        handled = 0;
        budget = Math.min(MAX_BUDGET_NANOS, BUDGET_NANOS + CATCH_UP_NANOS * behind);
        boolean left = processor.incariProcessQueuedPackets(SPENT);
        behind = left ? behind + 1 : 0;
        return left;
    }

    /** Asked before each packet: whether this frame's share is spent. The first is always handled. */
    private static boolean spent() {
        return handled++ > 0 && clock.getAsLong() - frameStart >= budget;
    }

    /** Frames in a row that have left packets for the next. */
    static int behind() {
        return behind;
    }
}
