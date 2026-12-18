package meteorport.util;

import java.util.Random;

/** Small shared helpers, Meteor's Utils: timers, randomness, numbers. */
public final class Utils {

    /** The port's shared random source. Game thread only. */
    public static final Random RANDOM = new Random();

    private Utils() {}

    /**
     * A millisecond timer for "do this every N" logic. TeaVM maps {@code System.nanoTime} onto the
     * browser's clock, so this behaves the same on desktop and in the browser.
     */
    public static final class Timer {

        private long start;

        /** A timer that has already elapsed. */
        public Timer() {
            reset();
        }

        public void reset() {
            start = System.nanoTime();
        }

        /** Milliseconds since the last reset. */
        public long elapsed() {
            return (System.nanoTime() - start) / 1_000_000L;
        }

        /** Whether at least {@code ms} have passed (and resets when they have). */
        public boolean passed(long ms) {
            if (elapsed() >= ms) {
                reset();
                return true;
            }
            return false;
        }
    }

    /** A random integer in {@code [min, max]}, both included. */
    public static int randomInt(int min, int max) {
        return min + RANDOM.nextInt(Math.max(1, max - min + 1));
    }

    /** A random double in {@code [min, max)}. */
    public static double randomDouble(double min, double max) {
        return min + RANDOM.nextDouble() * (max - min);
    }

    /** Clamps a value into a range. */
    public static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    /** Squared distance between two points, for cheap range checks. */
    public static double distanceSquared(double ax, double ay, double az, double bx, double by, double bz) {
        double dx = ax - bx;
        double dy = ay - by;
        double dz = az - bz;
        return dx * dx + dy * dy + dz * dz;
    }
}
