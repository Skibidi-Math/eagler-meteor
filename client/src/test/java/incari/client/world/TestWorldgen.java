package incari.client.world;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/**
 * The world generation steps before terrain, as the server runs them since 26.4: each chunk's
 * noise biomes (a cell every four blocks), then its biomes block by block, upscaled from its own
 * and its neighbours' noise biomes.
 */
final class TestWorldgen {

    static final LevelHeightAccessor HEIGHT = LevelHeightAccessor.create(-64, 384);

    private TestWorldgen() {}

    /** The random state the server's {@code ChunkMap} makes for a level of this generator. */
    static RandomState randomState(HolderGetter<NormalNoise> noises, long seed, ChunkGenerator generator) {
        return RandomState.createForGenerator(noises, seed, generator, HEIGHT);
    }

    /** As {@link #randomState(HolderGetter, long, ChunkGenerator)}, from a registry access. */
    static RandomState randomState(
            net.minecraft.core.HolderLookup.Provider registries, long seed, ChunkGenerator generator) {
        return randomState(registries.lookupOrThrow(Registries.NOISE), seed, generator);
    }

    /**
     * The chunks from minX, minZ to maxX, maxZ (inclusive) at the biomes step. Their neighbours get
     * noise biomes too, as the server's upscale step needs them, but aren't returned.
     */
    static Map<ChunkPos, ProtoChunk> biomes(
            ChunkGenerator generator,
            RandomState randomState,
            PalettedContainerFactory containers,
            int minX,
            int minZ,
            int maxX,
            int maxZ) {
        Map<ChunkPos, ProtoChunk> noise = new HashMap<>();
        for (int x = minX - 1; x <= maxX + 1; x++) {
            for (int z = minZ - 1; z <= maxZ + 1; z++) {
                ProtoChunk chunk = new ProtoChunk(new ChunkPos(x, z), UpgradeData.EMPTY, HEIGHT, containers, null);
                generator
                        .createNoiseBiomes(randomState, Blender.empty(), chunk, containers)
                        .join();
                chunk.setPersistedStatus(ChunkStatus.NOISE_BIOMES);
                noise.put(chunk.getPos(), chunk);
            }
        }
        NoiseBiomeResolver resolver = (quartX, quartY, quartZ) -> Objects.requireNonNull(Objects.requireNonNull(
                                noise.get(new ChunkPos(QuartPos.toSection(quartX), QuartPos.toSection(quartZ))))
                        .getNoiseBiomeChunk())
                .getNoiseBiome(quartX, quartY, quartZ);
        Map<ChunkPos, ProtoChunk> chunks = new HashMap<>();
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                ProtoChunk chunk = Objects.requireNonNull(noise.get(new ChunkPos(x, z)));
                generator.createBiomes(resolver, randomState, chunk).join();
                chunk.setPersistedStatus(ChunkStatus.BIOMES);
                chunks.put(chunk.getPos(), chunk);
            }
        }
        return chunks;
    }
}
