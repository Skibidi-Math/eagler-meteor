package incari.client.world;

import static org.assertj.core.api.Assertions.assertThat;

import incari.client.testing.VanillaRegistries;
import java.lang.reflect.Proxy;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DecoratedPotBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class BlockSoundCacheTest {

    private static RegistryAccess registries;

    @BeforeAll
    static void load() {
        registries = VanillaRegistries.load();
    }

    /** A level that answers only which side it's on and its registries, all the cache asks. */
    private static LevelReader level(boolean clientSide, RegistryAccess access) {
        return (LevelReader) Proxy.newProxyInstance(
                LevelReader.class.getClassLoader(),
                new Class<?>[] {LevelReader.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "isClientSide" -> clientSide;
                    case "registryAccess" -> access;
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    /** The game's own answer. */
    private static BlockSoundSet game(BlockState state, RegistryAccess access) {
        return state.getSounds().flatMap(access::get).map(Holder::value).orElse(BlockSoundSet.EMPTY);
    }

    @Test
    void everyStateMatchesTheGameOnBothSides() {
        LevelReader client = level(true, registries);
        LevelReader server = level(false, registries);
        for (var block : BuiltInRegistries.BLOCK) {
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                BlockSoundSet expected = game(state, registries);
                assertThat(BlockSoundCache.get(state, client)).isSameAs(expected);
                assertThat(BlockSoundCache.get(state, client)).isSameAs(expected);
                assertThat(BlockSoundCache.get(state, server)).isSameAs(expected);
            }
        }
    }

    @Test
    void stateDependentSetsStayApart() {
        LevelReader client = level(true, registries);
        BlockState whole = Blocks.DECORATED_POT.defaultBlockState();
        BlockState cracked = whole.setValue(DecoratedPotBlock.CRACKED, true);
        assertThat(BlockSoundCache.get(cracked, client)).isSameAs(game(cracked, registries));
        assertThat(BlockSoundCache.get(whole, client)).isSameAs(game(whole, registries));
        assertThat(game(whole, registries)).isNotSameAs(game(cracked, registries));
    }

    @Test
    void newRegistriesOnOneSideDropOnlyThatSidesEntries() {
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockSoundSet real = game(stone, registries);
        assertThat(real).isNotSameAs(BlockSoundSet.EMPTY);

        assertThat(BlockSoundCache.get(stone, level(true, registries))).isSameAs(real);
        assertThat(BlockSoundCache.get(stone, level(false, registries))).isSameAs(real);

        // The client joins a world whose registries lack the set: a new access, a new answer.
        assertThat(BlockSoundCache.get(stone, level(true, RegistryAccess.EMPTY)))
                .isSameAs(BlockSoundSet.EMPTY);
        // The server's entry is untouched by it.
        assertThat(BlockSoundCache.get(stone, level(false, registries))).isSameAs(real);
        // And back: the old access is looked up afresh, not confused with the empty one.
        assertThat(BlockSoundCache.get(stone, level(true, registries))).isSameAs(real);
    }
}
