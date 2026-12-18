package incari.framework.event;

/** Receives {@link Events#BLOCK_BREAK}. */
@FunctionalInterface
public interface BlockBreakListener {

    /** A block the player is breaking. */
    void onBlockBreak(BlockBreak blockBreak);
}
