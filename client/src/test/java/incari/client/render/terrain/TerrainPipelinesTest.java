package incari.client.render.terrain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.renderer.oit.OitStage;
import org.junit.jupiter.api.Test;

/** Every combination of terrain pipeline parameters has a slot of its own in the table. */
class TerrainPipelinesTest {

    @Test
    void slotsAreDistinctAndInTheTable() {
        Set<Integer> seen = new HashSet<>();
        OitStage[] stages = {null, OitStage.DEPTH_BOUNDS, OitStage.TRANSMITTANCE, OitStage.ACCUMULATE};
        for (int layer = 0; layer < TerrainPipelines.LAYERS; layer++) {
            for (int flags = 0; flags < 32; flags++) {
                for (OitStage stage : stages) {
                    int slot = TerrainPipelines.slot(
                            layer,
                            (flags & 1) != 0,
                            (flags & 2) != 0,
                            (flags & 4) != 0,
                            (flags & 8) != 0,
                            stage,
                            (flags & 16) != 0);
                    assertThat(slot).isBetween(0, TerrainPipelines.SLOTS - 1);
                    assertThat(seen.add(slot)).isTrue();
                }
            }
        }
        assertThat(seen).hasSize(TerrainPipelines.SLOTS);
    }
}
