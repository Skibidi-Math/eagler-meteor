package incari.mesher;

/**
 * Whether block seeds are drawn uniform while a section meshes: the No Texture Rotations
 * module's render-wide choice, the mod's constant {@code 67L} in place of every block
 * position's own seed, so no model variant or plant offset carries its position in it. The
 * client sets this before the terrain rebuild the module asks for; workers read it as they
 * mesh, one volatile read per seed.
 */
public final class SeedPolicy {

    /** The mod's own constant, its {@code UNIFORM_RENDERING_SEED}. */
    public static final long UNIFORM_SEED = 67L;

    private static volatile boolean uniform;

    private SeedPolicy() {}

    /** Whether every block seeds its model draw with {@link #UNIFORM_SEED}. */
    public static boolean uniform() {
        return uniform;
    }

    /** The client-side switch; set before the rebuild that re-meshes with it. */
    public static void uniform(boolean on) {
        uniform = on;
    }
}
