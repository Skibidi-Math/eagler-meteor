package incari.client.world;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;

/**
 * The arrays the biomes step works in, reused from one chunk to the next. Each chunk's {@code
 * CachedChunkBiomeResolver} (26.4) holds the noise biomes of the chunk and a margin around it,
 * 6x98x6 of them, and three jitter values for each: about 100 kB of new arrays a chunk, the
 * doubles alone 85 kB, close to V8's limit for ordinary objects.
 *
 * <p>The resolver is made, fills every entry it reads, sets the chunk's biomes and is dropped
 * within one call of the biomes step ({@code ChunkGenerator.createBiomes}), on one thread; nothing
 * else makes one. So a thread can hand the same arrays to its next chunk: they may be longer than
 * asked for, and the resolver reads only the part it filled.
 */
public final class BiomeScratch {

    private static boolean enabled;

    private static final ThreadLocal<Arrays> ARRAYS = ThreadLocal.withInitial(Arrays::new);

    private BiomeScratch() {}

    /** Off unless the page turns it on ({@code ?biomescratch=game} leaves it off, to compare). */
    public static void setEnabled(boolean on) {
        enabled = on;
    }

    /** Hook ({@code CachedChunkBiomeResolver}'s constructor): room for {@code size} noise biomes. */
    public static Holder<Biome>[] holders(int size) {
        if (!enabled) {
            return newHolders(size);
        }
        Arrays arrays = ARRAYS.get();
        if (arrays.holders.length < size) {
            arrays.holders = newHolders(size);
        }
        return arrays.holders;
    }

    /** Hook ({@code CachedChunkBiomeResolver}'s constructor): room for {@code size} jitter values. */
    public static double[] fiddles(int size) {
        if (!enabled) {
            return new double[size];
        }
        Arrays arrays = ARRAYS.get();
        if (arrays.fiddles.length < size) {
            arrays.fiddles = new double[size];
        }
        return arrays.fiddles;
    }

    @SuppressWarnings("unchecked") // An array of holders holds only what's put in: biomes here.
    private static Holder<Biome>[] newHolders(int size) {
        return (Holder<Biome>[]) new Holder<?>[size];
    }

    /** One thread's arrays. */
    private static final class Arrays {
        Holder<Biome>[] holders = newHolders(0);
        double[] fiddles = new double[0];
    }
}
