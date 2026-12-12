package incari.framework.event;

/**
 * A block the player is breaking, as {@link Events#BLOCK_BREAK} hands it to listeners. One object,
 * reused: listeners read and cancel it during the call and keep no reference.
 */
public final class BlockBreak {

    private int x;
    private int y;
    private int z;
    private String blockName = "";
    private float progress;
    private boolean cancelled;

    /** The game's side: fills the carrier for this break. */
    public void reset(int x, int y, int z, String blockName, float progress) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.blockName = blockName;
        this.progress = progress;
        this.cancelled = false;
    }

    /** The block's x. */
    public int x() {
        return x;
    }

    /** The block's y. */
    public int y() {
        return y;
    }

    /** The block's z. */
    public int z() {
        return z;
    }

    /** The block's id, e.g. {@code minecraft:stone}. */
    public String blockName() {
        return blockName;
    }

    /** How far the break is along, 0 to 1. */
    public float progress() {
        return progress;
    }

    /** Whether a listener cancelled the break: the game drops the swing this tick. */
    public boolean isCancelled() {
        return cancelled;
    }

    /** Cancels the break this tick. */
    public void cancel() {
        cancelled = true;
    }
}
