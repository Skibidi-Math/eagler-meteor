package incari.client.memory;

import incari.client.platform.ClientPlatform;
import net.minecraft.util.ThreadingDetector;

/**
 * One threading detector for every block and biome container where the game's threads all run on
 * one thread (ADR 0086). Each container makes its own, to catch two threads writing it at once:
 * on one thread those checks are skipped (ADR 0030), but each detector still holds a semaphore and
 * a lock, nine objects in the page's class library. That's two detectors a section, and one more
 * for every section the mesher copies: about 140,000 objects at render distance 8, each one for
 * the collector to visit and, as chunks come and go, to move to its old generation and collect
 * there. {@code ?detectors=game} gives each container its own, as the game does.
 */
public final class PaletteDetectors {

    private static final String NAME = "PalettedContainer";
    private static final ThreadingDetector SHARED = new ThreadingDetector(NAME);
    private static volatile boolean enabled = true;

    private PaletteDetectors() {}

    public static void setEnabled(boolean on) {
        enabled = on;
    }

    /** Hook ({@code PalettedContainer}'s field): the detector for a new container. */
    public static ThreadingDetector forContainer() {
        return enabled && ClientPlatform.oneThread() ? SHARED : new ThreadingDetector(NAME);
    }
}
