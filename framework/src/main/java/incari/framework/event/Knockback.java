package incari.framework.event;

/**
 * A push the server gave the player's motion (knockback from a hit, an explosion, a fishing rod),
 * as {@link Events#KNOCKBACK} hands it to listeners. One object, reused: listeners read and change
 * it during the call and keep no reference.
 *
 * <p>The values are the velocity the game is about to add to the player, in blocks per tick.
 */
public final class Knockback {

    private double x;
    private double y;
    private double z;
    private boolean cancelled;

    /** The game's side: fills the carrier for this push. */
    public void reset(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.cancelled = false;
    }

    /** The push along x. */
    public double x() {
        return x;
    }

    /** The push along y. */
    public double y() {
        return y;
    }

    /** The push along z. */
    public double z() {
        return z;
    }

    /** Sets the push along x. */
    public void setX(double x) {
        this.x = x;
    }

    /** Sets the push along y. */
    public void setY(double y) {
        this.y = y;
    }

    /** Sets the push along z. */
    public void setZ(double z) {
        this.z = z;
    }

    /** Sets the whole push. */
    public void set(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    /** Whether a listener cancelled the push: the player isn't moved at all. */
    public boolean isCancelled() {
        return cancelled;
    }

    /** Cancels the push. */
    public void cancel() {
        cancelled = true;
    }
}
