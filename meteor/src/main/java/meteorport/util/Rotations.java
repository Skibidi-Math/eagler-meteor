package meteorport.util;

import org.jspecify.annotations.Nullable;

/**
 * Server-side rotations, Meteor-style: a module queues the direction it needs and the adapter
 * applies it to the movement packets the game sends (docs/meteor/PATCHES.md), without snapping the
 * player's view unless asked. Higher priorities take over from lower ones; the queue clears itself
 * once its ticks run out.
 */
public final class Rotations {

    /** A module that would rather have the direction than not, but yields to anything else. */
    public static final int PRIORITY_LOW = 1;
    /** Combat aiming: the usual choice. */
    public static final int PRIORITY_MEDIUM = 2;
    /** Anti-cheat-critical directions (Scaffold under a server). */
    public static final int PRIORITY_HIGH = 3;

    /** A direction: the yaw and pitch the server should see, in degrees. */
    public record Rotation(float yaw, float pitch) {}

    private static @Nullable Rotation current;
    private static int priority;
    private static int ticksLeft;
    private static boolean snapView;

    private Rotations() {}

    /**
     * Queues {@code yaw} and {@code pitch} for the next {@code ticks} movement packets, unless a
     * queued rotation of a higher priority still stands. {@code snapView} also turns the player's
     * actual view (Meteor's "snap" modules, AimAssist).
     */
    public static void queue(float yaw, float pitch, int priority, int ticks, boolean snapView) {
        if (current != null && priority < Rotations.priority) {
            return;
        }
        current = new Rotation(wrapDegrees(yaw), pitch);
        Rotations.priority = priority;
        Rotations.ticksLeft = ticks;
        Rotations.snapView = snapView;
    }

    /** Drops the queued rotation (a module turned off). */
    public static void clear() {
        current = null;
        ticksLeft = 0;
    }

    /** The rotation the adapter should put in the next movement packet, or {@code null}. */
    public static @Nullable Rotation peek() {
        return current;
    }

    /** Whether the player's view snaps to the queued rotation too. */
    public static boolean snapView() {
        return snapView;
    }

    /** The adapter calls this once a movement packet carried the rotation. */
    public static void consumed() {
        if (ticksLeft > 0 && --ticksLeft == 0) {
            current = null;
        }
    }

    /** The direction from an eye position to a point: yaw, pitch. */
    public static Rotation to(double fromX, double fromY, double fromZ, double toX, double toY, double toZ) {
        double dx = toX - fromX;
        double dy = toY - fromY;
        double dz = toZ - fromZ;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0f;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
        return new Rotation(yaw, pitch);
    }

    /** The direction from an eye position to an entity's box (Meteor's aim point): yaw, pitch. */
    public static Rotation toEntity(double fromX, double fromY, double fromZ, meteorport.game.EntityView entity) {
        double boxTop = entity.y() + entity.eyeHeight();
        double targetY = Math.min(boxTop, Math.max(entity.y(), fromY - 0.2));
        return to(fromX, fromY, fromZ, entity.x(), targetY + entity.eyeHeight() * 0.4, entity.z());
    }

    /** Wraps an angle into -180 to 180. */
    public static float wrapDegrees(float degrees) {
        float wrapped = degrees % 360.0f;
        if (wrapped >= 180.0f) {
            wrapped -= 360.0f;
        }
        if (wrapped < -180.0f) {
            wrapped += 360.0f;
        }
        return wrapped;
    }

    /** How far two yaws are apart, in degrees, -180 to 180. */
    public static float yawDifference(float from, float to) {
        return wrapDegrees(to - from);
    }
}
