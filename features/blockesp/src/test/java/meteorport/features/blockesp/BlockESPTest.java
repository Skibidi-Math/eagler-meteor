package meteorport.features.blockesp;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;


class BlockESPTest {

    @Test
    void theIdsParseWithOrWithoutTheNamespace() {
        BlockESP module = new BlockESP();
        module.blocksSetting().set("minecraft:spawner, ancient_debris");
        assertThat(module.wantedBlocks())
                .containsExactlyInAnyOrder("minecraft:spawner", "minecraft:ancient_debris");
    }

    @Test
    void blanksAndJunkDrop() {
        BlockESP module = new BlockESP();
        module.blocksSetting().set(" , spawner ,, ");
        assertThat(module.wantedBlocks()).containsExactly("minecraft:spawner");
    }

    @Test
    void theCapKeepsAScanFinite() {
        assertThat(BlockESP.MAX_SCANNED).isGreaterThan(0);
        assertThat(BlockESP.MAX_DRAWN).isLessThan(BlockESP.MAX_SCANNED);
    }
}
