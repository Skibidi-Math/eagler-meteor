package incari.client.particle;

import java.lang.ref.WeakReference;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.attribute.AmbientParticle;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.jspecify.annotations.Nullable;

/**
 * The ambient particles a position may spawn, worked out once per biome a tick (ADR 0031) instead
 * of once per position. Each tick {@code ClientLevel.animateTick} samples 1334 random positions
 * around the player and asks each for its ambient particles: the dimension's value, then the
 * biome's modifier, then the time of day and the weather, run through every time. In a crowded
 * scene that was a tenth of the page's work.
 *
 * <p>Exact: the attribute's only layer that reads the position is the biome's
 * ({@code EnvironmentAttributeSystem.addBiomeLayerForAttribute}), which looks up the block's biome
 * ({@code BiomeResolver.getBiome} at the floored position, per block since 26.4), and
 * the other layers (constants, the clock, the weather) don't change within one tick. So two
 * positions of one biome get the same value, and the first is kept for the rest of the tick. The
 * biome is still looked up per position.
 *
 * <p>Most worlds have no biome that changes the particles: in the overworld and the end, every
 * position gets the same value in a tick, so it is worked out once and no biome is looked up at all
 * (ADR 0084). That holds while no chunk the client has been sent in this world has such a biome in
 * its palette ({@link #chunkLoaded}; a palette may list a biome no block has any more, which only
 * keeps the lookups), and plains, which the game gives positions in no chunk, has none. The Nether's
 * and any server's own biomes with particles take the per-biome way above.
 *
 * <p>Render thread only (the game ticks there).
 */
public final class AmbientParticles {

    /** Biomes kept a tick: a few at most are within the sampled 32 blocks; more go the game's way. */
    private static final int SLOTS = 8;

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static final @Nullable Holder<Biome>[] BIOMES = new Holder[SLOTS];

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static final List<AmbientParticle>[] VALUES = new List[SLOTS];

    private static int kept;

    /** The world the client has been sent a chunk with a biome that has particles in, if any. */
    private static WeakReference<@Nullable ClientLevel> particleBiomesIn = new WeakReference<>(null);

    /** Whether the tick's first position is still to come ({@link #at} then works out the rest). */
    private static boolean tickStarting = true;

    /** Whether no position's biome changes this tick's value: then it is {@link #tickValue}. */
    private static boolean sameEverywhere;

    private static @Nullable List<AmbientParticle> tickValue;

    private static volatile boolean enabled = true;

    private AmbientParticles() {}

    /** Whether values are kept (the page's {@code ?ambient=game} turns it off, to compare). */
    public static void setEnabled(boolean on) {
        enabled = on;
    }

    /** Hook (start of {@code ClientLevel.animateTick}): a new tick, whose values aren't known yet. */
    public static void beginTick() {
        for (int i = 0; i < kept; i++) {
            BIOMES[i] = null;
            VALUES[i] = List.of();
        }
        kept = 0;
        tickStarting = true;
        tickValue = null;
    }

    /**
     * Hook ({@code ClientLevel.onChunkLoaded}: a chunk's blocks or biomes came from the server):
     * notes the world if the chunk has a biome with particles.
     */
    @SuppressWarnings("ReferenceEquality") // the client's one level
    public static void chunkLoaded(ClientLevel level, int chunkX, int chunkZ) {
        if (!enabled || particleBiomesIn.get() == level) {
            return;
        }
        LevelChunk chunk = level.getChunkSource().getChunk(chunkX, chunkZ, false);
        if (chunk == null) {
            return;
        }
        for (LevelChunkSection section : chunk.getSections()) {
            if (section.getBiomes().maybeHas(AmbientParticles::hasParticles)) {
                particleBiomesIn = new WeakReference<>(level);
                return;
            }
        }
    }

    /** Whether {@code biome} changes the ambient particles. */
    static boolean hasParticles(Holder<Biome> biome) {
        return biome.value().getAttributes().contains(EnvironmentAttributes.AMBIENT_PARTICLES);
    }

    /**
     * Hook ({@code ClientLevel.doAnimateTick}): what
     * {@code level.environmentAttributes().getValue(EnvironmentAttributes.AMBIENT_PARTICLES, pos)}
     * gives.
     */
    @SuppressWarnings("ReferenceEquality") // A biome's holder is the registry's one instance.
    public static List<AmbientParticle> at(ClientLevel level, BlockPos pos) {
        if (!enabled) {
            return level.environmentAttributes().getValue(EnvironmentAttributes.AMBIENT_PARTICLES, pos);
        }
        if (tickStarting) {
            tickStarting = false;
            // Plains is what a position in no chunk gets (a server's registry may lack it: then the
            // game's way).
            sameEverywhere = particleBiomesIn.get() != level
                    && level.registryAccess()
                            .lookupOrThrow(Registries.BIOME)
                            .get(Biomes.PLAINS)
                            .map(plains -> !hasParticles(plains))
                            .orElse(false);
        }
        if (sameEverywhere) {
            List<AmbientParticle> value = tickValue;
            if (value == null) {
                value = level.environmentAttributes().getValue(EnvironmentAttributes.AMBIENT_PARTICLES, pos);
                tickValue = value;
            }
            return value;
        }
        // The biome layer reads the block's own biome (biomes are per block since 26.4).
        Holder<Biome> biome = level.getBiome(pos);
        for (int i = 0; i < kept; i++) {
            if (BIOMES[i] == biome) {
                return VALUES[i];
            }
        }
        List<AmbientParticle> value =
                level.environmentAttributes().getValue(EnvironmentAttributes.AMBIENT_PARTICLES, pos);
        keep(biome, value);
        return value;
    }

    private static void keep(Holder<Biome> biome, List<AmbientParticle> value) {
        if (kept < SLOTS) {
            BIOMES[kept] = biome;
            VALUES[kept] = value;
            kept++;
        }
    }
}
