package incari.client.world;

import java.util.function.Supplier;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.levelgen.RandomState;
import org.jspecify.annotations.Nullable;

/**
 * The biome each chunk's carvers come from, kept for the chunks a terrain helper builds next. A
 * chunk's carvers reach 8 chunks out, so its carving mask asks for the carver biome of the 17x17
 * chunks around it: on the server each answer is cached in that chunk ({@code
 * ChunkAccess.carverBiome}), but a helper has no neighbours to cache in ({@link RemoteTerrain}), so
 * every one was a climate sample and a search of the biome parameters' tree, 289 a chunk, mostly
 * the same as the last chunk's.
 *
 * <p>The answer depends only on the generator, its random state and the chunk: the server's own
 * cache gives one chunk's answer to every chunk that asks. Here a thread keeps the last 32x32
 * chunks' answers by position modulo 32, so a 17x17 window never has two chunks in one slot, and
 * forgets them all when the generator or random state changes. Bounded: 1024 entries a thread.
 */
public final class CarverBiomes {

    private static final int SIZE = 32;
    private static final int MASK = SIZE - 1;

    private static boolean enabled;

    private static final ThreadLocal<Cache> CACHES = ThreadLocal.withInitial(Cache::new);

    private CarverBiomes() {}

    /** Off unless the page turns it on ({@code ?carverbiomes=game} leaves it off, to compare). */
    public static void setEnabled(boolean on) {
        enabled = on;
    }

    /**
     * Hook ({@code NoiseBasedChunkGenerator.generateCarvingMask}, with no region to cache in): the
     * carver biome of the chunk at {@code chunkX}, {@code chunkZ}, worked out by {@code compute} if
     * this thread hasn't kept it.
     */
    // The same generator and random state objects, not equal ones: they're what the answers belong to.
    @SuppressWarnings("ReferenceEquality")
    public static BiomeGenerationSettings get(
            Object generator,
            RandomState randomState,
            int chunkX,
            int chunkZ,
            Supplier<BiomeGenerationSettings> compute) {
        if (!enabled) {
            return compute.get();
        }
        Cache cache = CACHES.get();
        if (cache.generator != generator || cache.randomState != randomState) {
            cache.clear(generator, randomState);
        }
        int slot = (chunkX & MASK) * SIZE + (chunkZ & MASK);
        long key = pack(chunkX, chunkZ);
        BiomeGenerationSettings kept = cache.values[slot];
        if (kept != null && cache.keys[slot] == key) {
            return kept;
        }
        BiomeGenerationSettings settings = compute.get();
        cache.keys[slot] = key;
        cache.values[slot] = settings;
        return settings;
    }

    private static long pack(int x, int z) {
        return ((long) x << 32) | (z & 0xFFFFFFFFL);
    }

    /** One thread's answers, for one generator and random state. */
    private static final class Cache {
        final long[] keys = new long[SIZE * SIZE];
        final @Nullable BiomeGenerationSettings[] values = new BiomeGenerationSettings[SIZE * SIZE];

        @Nullable
        Object generator;

        @Nullable
        RandomState randomState;

        void clear(Object generator, RandomState randomState) {
            this.generator = generator;
            this.randomState = randomState;
            java.util.Arrays.fill(values, null);
        }
    }
}
