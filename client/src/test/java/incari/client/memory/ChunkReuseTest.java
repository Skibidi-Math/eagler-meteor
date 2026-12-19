package incari.client.memory;

import static org.assertj.core.api.Assertions.assertThat;

import incari.client.testing.VanillaRegistries;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Random;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * A section an unloaded chunk had reads a chunk packet into the same blocks and biomes a new
 * section does ({@link ChunkReuse}), whatever either held: one block, a few, a palette's worth
 * or more, the global palette.
 */
class ChunkReuseTest {

    /** How many different blocks a section holds: each a different palette in the game. */
    private static final int[] KINDS = {1, 3, 14, 40, 300};

    private static PalettedContainerFactory factory;
    private static List<Holder.Reference<Biome>> biomes;

    @BeforeAll
    static void load() {
        RegistryAccess registries = VanillaRegistries.load();
        factory = PalettedContainerFactory.create(registries);
        biomes = registries
                .lookupOrThrow(Registries.BIOME)
                .listElements()
                .limit(20)
                .toList();
    }

    @Test
    void aUsedSectionReadsAPacketAsANewOneDoes() {
        int seed = 0;
        for (int sent : KINDS) {
            for (int held : KINDS) {
                LevelChunkSection source = section(sent, seed++);
                FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
                source.write(packet);

                LevelChunkSection fresh = new LevelChunkSection(factory);
                fresh.read(new FriendlyByteBuf(packet.copy()));
                LevelChunkSection used = section(held, seed++);
                used.read(new FriendlyByteBuf(packet.copy()));

                String what = sent + " kinds of block read over " + held;
                assertThat(used.hasOnlyAir()).as(what).isEqualTo(fresh.hasOnlyAir());
                assertThat(used.hasFluid()).as(what).isEqualTo(fresh.hasFluid());
                for (int y = 0; y < 16; y++) {
                    for (int z = 0; z < 16; z++) {
                        for (int x = 0; x < 16; x++) {
                            assertThat(used.getBlockState(x, y, z))
                                    .as("%s, block %d %d %d", what, x, y, z)
                                    .isSameAs(fresh.getBlockState(x, y, z))
                                    .isSameAs(source.getBlockState(x, y, z));
                        }
                    }
                }
                for (int y = 0; y < 4; y++) {
                    for (int z = 0; z < 4; z++) {
                        for (int x = 0; x < 4; x++) {
                            assertThat(used.getBiomes().get(x, y, z))
                                    .as("%s, biome %d %d %d", what, x, y, z)
                                    .isSameAs(fresh.getBiomes().get(x, y, z))
                                    .isSameAs(source.getBiomes().get(x, y, z));
                        }
                    }
                }
            }
        }
    }

    /** A section of {@code kinds} different blocks (and as many biomes, up to 20), placed at random. */
    private static LevelChunkSection section(int kinds, int seed) {
        Random random = new Random(seed);
        int first = 1 + random.nextInt(1000);
        PalettedContainer<BlockState> states = factory.createForBlockStates();
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    states.set(x, y, z, Block.stateById(first + random.nextInt(kinds)));
                }
            }
        }
        PalettedContainer<Holder<Biome>> sectionBiomes = factory.createForBiomes();
        int biomeKinds = Math.min(kinds, biomes.size());
        for (int y = 0; y < 4; y++) {
            for (int z = 0; z < 4; z++) {
                for (int x = 0; x < 4; x++) {
                    sectionBiomes.set(x, y, z, biomes.get(random.nextInt(biomeKinds)));
                }
            }
        }
        return new LevelChunkSection(states, sectionBiomes);
    }
}
