package incari.client.world;

import incari.client.testing.VanillaRegistries;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/**
 * Times the overworld's terrain step (biomes, then noise, surface and carvers) on the JVM, with the
 * browser's world generation changes on: 48 chunks a round, 16 rounds, the last 8 reported. For
 * comparing a world generation change before a browser build; JVM shares don't transfer to the page
 * exactly, but this step is plain computation in both. Runs only with {@code INCARI_BENCH} set:
 * {@code INCARI_BENCH=1 ./gradlew :client:test --tests '*TerrainStepBench*' -i}.
 */
class TerrainStepBench {

    private static final int ROUNDS = 16;

    @Test
    void terrainStep() {
        Assumptions.assumeTrue(System.getenv("INCARI_BENCH") != null, "INCARI_BENCH not set");
        RegistryAccess.Frozen registries = VanillaRegistries.load();
        PalettedContainerFactory containers = PalettedContainerFactory.create(registries);
        Heights.setEnabled(true);
        DensityBranches.setEnabled(on("densitychoices"));
        PositionalRandoms.setEnabled(on("randoms"));
        Holder<NoiseGeneratorSettings> settings =
                registries.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD);
        NoiseBasedChunkGenerator generator = new NoiseBasedChunkGenerator(
                MultiNoiseBiomeSource.createFromPreset(registries
                        .lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                        .getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD)),
                settings);
        long seed = 20260928L;
        RandomState randomState =
                RandomState.createForTesting(registries.lookupOrThrow(Registries.NOISE), seed, settings.value());
        StructureManager structures = noStructures();
        long total = 0;
        for (int round = 0; round < ROUNDS; round++) {
            // A new area each round, as a flight over fresh terrain.
            int chunkX = round * 8;
            Map<ChunkPos, ProtoChunk> chunks =
                    TestWorldgen.biomes(generator, randomState, containers, chunkX - 1, -1, chunkX + 8, 6);
            long start = System.nanoTime();
            for (int x = chunkX; x < chunkX + 8; x++) {
                for (int z = 0; z < 6; z++) {
                    ProtoChunk chunk = chunks.get(new ChunkPos(x, z));
                    generator
                            .buildTerrain(
                                    chunk,
                                    Blender.empty(),
                                    randomState,
                                    structures,
                                    null,
                                    chunk.collectBiomesInPalette(new HashSet<>()))
                            .join();
                }
            }
            long elapsed = System.nanoTime() - start;
            if (round >= ROUNDS / 2) {
                total += elapsed;
            }
            System.out.printf("round %2d: %.2f ms a chunk%n", round, elapsed / 48.0 / 1e6);
        }
        System.out.printf(
                "terrain step: %.3f ms a chunk over the last %d rounds%n",
                total / 48.0 / (ROUNDS / 2) / 1e6, ROUNDS / 2);
    }

    /** A change is on unless {@code INCARI_BENCH_OFF} names it (comma-separated), to compare. */
    private static boolean on(String name) {
        String off = System.getenv("INCARI_BENCH_OFF");
        return off == null || !List.of(off.split(",")).contains(name);
    }

    @SuppressWarnings("NullAway") // Never reads its level: every lookup is answered here.
    private static StructureManager noStructures() {
        return new StructureManager(null, null, null) {
            @Override
            public List<StructureStart> startsForStructure(int x, int z, Predicate<Structure> matcher) {
                return List.of();
            }
        };
    }
}
