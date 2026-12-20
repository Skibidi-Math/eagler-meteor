package incari.client.world;

import static org.assertj.core.api.Assertions.assertThat;

import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** {@link SurfaceBuffers} hands a thread's buffers out again per chunk, in order, zeroed. */
class SurfaceBuffersTest {

    @AfterEach
    void off() {
        SurfaceBuffers.setEnabled(false);
    }

    @Test
    void theNextChunkGetsTheSameBuffersZeroed() {
        SurfaceBuffers.setEnabled(true);
        SurfaceBuffers.begin();
        DensityBuffer first = SurfaceBuffers.take(70_000);
        DensityBuffer second = SurfaceBuffers.take(60_000);
        assertThat(second).isNotSameAs(first);
        first.fill(3.0F);
        second.fill(4.0F);

        SurfaceBuffers.begin();
        DensityBuffer again = SurfaceBuffers.take(65_000);
        assertThat(again).isSameAs(first);
        assertThat(again.size()).isEqualTo(65_000);
        for (int i = 0; i < again.size(); i++) {
            assertThat(again.get(i)).isZero();
        }
        // Larger than the slot's buffer: a new one takes the slot.
        DensityBuffer larger = SurfaceBuffers.take(80_000);
        assertThat(larger).isNotSameAs(second);
        assertThat(larger.size()).isEqualTo(80_000);
    }

    @Test
    void smallVolumesAndTheGameWayAreMadeNew() {
        SurfaceBuffers.setEnabled(true);
        SurfaceBuffers.begin();
        DensityBuffer small = SurfaceBuffers.take(256);
        SurfaceBuffers.begin();
        assertThat(SurfaceBuffers.take(256)).isNotSameAs(small);

        SurfaceBuffers.setEnabled(false);
        SurfaceBuffers.begin();
        DensityBuffer off = SurfaceBuffers.take(70_000);
        SurfaceBuffers.begin();
        assertThat(SurfaceBuffers.take(70_000)).isNotSameAs(off);
    }
}
