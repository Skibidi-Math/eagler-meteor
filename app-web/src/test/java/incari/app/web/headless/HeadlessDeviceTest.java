package incari.app.web.headless;

import static org.assertj.core.api.Assertions.assertThat;

import com.mojang.renderpearl.api.device.DeviceLimits;
import org.junit.jupiter.api.Test;

/** The headless device's limits, each in its own field of 26.4's {@link DeviceLimits}. */
class HeadlessDeviceTest {

    @Test
    void reportsNoIndirectDrawsItCantMake() {
        DeviceLimits limits = HeadlessDevice.INFO.limits();
        assertThat(HeadlessDevice.INFO.features().multiDrawIndirect()).isFalse();
        assertThat(limits.maxDrawIndirectDrawCount()).isZero();
        assertThat(limits.maxMultiDrawDirectInterleavedDrawCount()).isZero();
    }

    @Test
    void texelBuffersFitTheTerrainsLargestHeap() {
        // SectionRenderDispatcher takes the smaller of the device's limit and its own 64 MB heaps,
        // in elements of the terrain's 16-byte texel format.
        assertThat((long) HeadlessDevice.INFO.limits().maxTexelBufferElements() * 16)
                .isGreaterThanOrEqualTo(64L << 20);
    }

    @Test
    void textureAndUniformLimitsAreWhereTheGameReadsThem() {
        DeviceLimits limits = HeadlessDevice.INFO.limits();
        assertThat(limits.maxTextureSize()).isEqualTo(8192);
        assertThat(limits.minUniformOffsetAlignment()).isEqualTo(256);
        assertThat(limits.maxMemoryAllocationSize()).isEqualTo(256L * 1024 * 1024);
    }
}
