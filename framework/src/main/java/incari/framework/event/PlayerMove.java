package incari.framework.event;

/**
 * The player's velocity for one physics step, as {@link Events#MOVE} hands it to listeners. One
 * object, reused every step: listeners read and change it during the call and keep no reference.
 *
 * <p>The values start as the physics step computed them (the player's motion for this step,
 * including gravity). A listener may change each axis or cancel the whole step (Flight freezes the
 * player in place); the game's collision still runs afterwards unless the step is cancelled.
 */
public final class PlayerMove {

    private double x;
    private double y;
    private double z;
    private boolean onGround;
    private boolean cancelled;

    /** The game's side: fills the carrier for this step. */
    public void reset(double x, double y, double z, boolean onGround) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.onGround = onGround;
        this.cancelled = false;
    }

    /** The step's motion along x. */
    public double x() {
        return x;
    }

    /** The step's motion along y. */
    public double y() {
        return y;
    }

    /** The step's motion along z. */
    public double z() {
        return z;
    }

    /** Whether the player stood on ground as the step began. */
    public boolean onGround() {
        return onGround;
    }

    /** Sets the step's motion along x. */
    public void setX(double x) {
        this.x = x;
    }

    /** Sets the step's motion along y. */
    public void setY(double y) {
        this.y = y;
    }

    /** Sets the step's motion along z. */
    public void setZ(double z) {
        this.z = z;
    }

    /** Sets the whole motion. */
    public void set(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    /** Whether a listener cancelled the step: the player keeps their position and stands still. */
    public boolean isCancelled() {
        return cancelled;
    }

    /** Cancels the step: the player doesn't move this tick at all. */
    public void cancel() {
        cancelled = true;
    }
}
