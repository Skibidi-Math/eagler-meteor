package incari.client.world;

import static org.assertj.core.api.Assertions.assertThat;

import incari.client.testing.VanillaRegistries;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Counts the overworld's per-block biome containers after the biomes step by bits per entry, and
 * how many of them hold palette entries nothing uses: 26.4's {@code CachedChunkBiomeResolver}
 * sizes a section's container for every noise biome within a cell of it, margin included.
 */
class BiomePalettesTest {

    private static RegistryAccess.Frozen registries;
    private static PalettedContainerFactory containers;

    @BeforeAll
    static void bootstrap() {
        registries = VanillaRegistries.load();
        containers = PalettedContainerFactory.create(registries);
    }

    @Test
    void countContainersByBits() {
        Holder<NoiseGeneratorSettings> settings =
                registries.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD);
        NoiseBasedChunkGenerator generator = new NoiseBasedChunkGenerator(
                MultiNoiseBiomeSource.createFromPreset(registries
                        .lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                        .getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD)),
                settings);
        long[] byBits = new long[16];
        long[] oversizedByBits = new long[16];
        long sections = 0;
        long unusedEntries = 0;
        long bytes = 0;
        long bytesIfTight = 0;
        int[][] areas = {{0, 0}, {37, -112}, {-300, 40}, {1000, 1000}, {-5000, 2500}};
        long[] seeds = {20260928L, -4172144997902289642L, 1L};
        for (long seed : seeds) {
            RandomState randomState =
                    RandomState.createForTesting(registries.lookupOrThrow(Registries.NOISE), seed, settings.value());
            for (int[] area : areas) {
                Map<ChunkPos, ProtoChunk> chunks = TestWorldgen.biomes(
                        generator, randomState, containers, area[0], area[1], area[0] + 5, area[1] + 5);
                for (ProtoChunk chunk : chunks.values()) {
                    for (LevelChunkSection section : chunk.getSections()) {
                        PalettedContainerRO<Holder<Biome>> biomes = section.getBiomes();
                        int bits = biomes.bitsPerEntry();
                        Set<Holder<Biome>> inPalette = new HashSet<>();
                        biomes.forEachInPalette(inPalette::add);
                        Set<Holder<Biome>> used = new HashSet<>();
                        biomes.count((biome, count) -> used.add(biome));
                        int tightBits = Mth.ceillog2(used.size());
                        sections++;
                        byBits[bits]++;
                        unusedEntries += inPalette.size() - used.size();
                        if (tightBits < bits) {
                            oversizedByBits[bits]++;
                        }
                        bytes += storageBytes(bits);
                        bytesIfTight += storageBytes(Math.min(bits, tightBits));
                    }
                }
            }
        }
        StringBuilder report = new StringBuilder("Biome containers after the biomes step: ")
                .append(sections)
                .append(" sections\n");
        for (int bits = 0; bits < byBits.length; bits++) {
            if (byBits[bits] > 0) {
                report.append(String.format(
                        "  %d bits: %d containers, %d with more bits than their biomes need%n",
                        bits, byBits[bits], oversizedByBits[bits]));
            }
        }
        report.append(String.format(
                "  unused palette entries: %d; packed storage %d bytes, %d if each had the bits its biomes need (%.1f%% less)%n",
                unusedEntries, bytes, bytesIfTight, bytes == 0 ? 0.0 : 100.0 * (bytes - bytesIfTight) / bytes));
        System.out.print(report);
        assertThat(sections).isPositive();
    }

    /** What a container's packed longs take: none for a single value. */
    private static long storageBytes(int bits) {
        if (bits == 0) {
            return 0;
        }
        int perLong = 64 / bits;
        return 8L * ((4096 + perLong - 1) / perLong);
    }
}
