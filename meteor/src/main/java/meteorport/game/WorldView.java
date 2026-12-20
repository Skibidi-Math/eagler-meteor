package meteorport.game;

/**
 * The world as the port's modules see it: block reads and sight lines. The adapter implements it
 * over the client's world; reads outside loaded chunks return air.
 */
public interface WorldView {

    /** The dimension id, e.g. {@code minecraft:overworld}. */
    String dimension();

    /** The world's time of day, in ticks. */
    long timeOfDay();

    /** {@code peaceful}, {@code easy}, {@code normal} or {@code hard}. */
    String difficulty();

    /** The highest y a player may build at. */
    int buildHeight();

    /** Whether the chunk holding this column is loaded. */
    boolean isLoaded(int x, int z);

    /** The block at a block position. */
    BlockStateView block(int x, int y, int z);

    /** The block containing this point. */
    BlockStateView block(double x, double y, double z);

    /**
     * The first block or entity the ray from {@code x, y, z} along {@code dirX, dirY, dirZ} meets
     * within {@code maxDistance}, or a miss. Direction need not be normalised.
     */
    HitView raycast(double x, double y, double z, double dirX, double dirY, double dirZ, double maxDistance);
}
