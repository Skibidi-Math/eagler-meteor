package meteorport.game;

/**
 * What a raycast met, as {@link WorldView#raycast} and {@link SelfView#raycast} return it. A
 * snapshot; modules keep no reference past the tick.
 */
public interface HitView {

    /** {@code block}, {@code entity} or {@code miss}. */
    String kind();

    /** Where the ray stopped, or the ray's end for a miss. */
    double x();

    double y();

    double z();

    /** The block position met, or {@code Integer.MIN_VALUE} when none. */
    int blockX();

    int blockY();

    int blockZ();

    /** The block face met: {@code up}, {@code down}, {@code north}... or {@code ""}. */
    String face();

    /** The entity id met, or {@code -1} when none. */
    int entityId();
}
