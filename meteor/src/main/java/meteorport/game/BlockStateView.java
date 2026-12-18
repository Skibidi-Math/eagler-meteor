package meteorport.game;

/**
 * One block's state as the port's modules see it: what it is and what it does. A cheap snapshot;
 * modules keep no reference past the tick.
 */
public interface BlockStateView {

    /** The block's id, e.g. {@code minecraft:stone}. */
    String id();

    boolean isAir();

    /** Water or lava. */
    boolean isLiquid();

    /** Whether it fully blocks a player's movement (not air, liquids, grass...). */
    boolean isSolid();

    /** Whether it fills its whole cell (for ESP and hole detection). */
    boolean isFullCube();

    /** How hard the block is bare-handed; 0 for instant breaks. */
    float hardness();

    /** The block entity's type, e.g. {@code minecraft:chest}, or {@code ""} for a plain block. */
    String blockEntity();

    /** Whether blocks can be placed into this cell (air, liquids, grass...). */
    boolean isReplaceable();
}
