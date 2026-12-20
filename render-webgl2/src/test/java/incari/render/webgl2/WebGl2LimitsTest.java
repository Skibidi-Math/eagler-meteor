package incari.render.webgl2;

import static org.assertj.core.api.Assertions.assertThat;

import com.mojang.renderpearl.api.device.DeviceLimits;
import incari.render.webgl2.shaders.TexelBuffers;
import org.junit.jupiter.api.Test;

/** Each limit the device reports lands in its own field of 26.4's {@link DeviceLimits}. */
class WebGl2LimitsTest {

    /** Distinct values, so a limit in the wrong field shows. */
    private static final int ANISOTROPY = 16;

    private static final int ALIGNMENT = 256;
    private static final int TEXTURE_SIZE = 4096;

    @Test
    void eachValueIsInItsField() {
        DeviceLimits limits = WebGl2Limits.of(ANISOTROPY, ALIGNMENT, TEXTURE_SIZE, true);
        assertThat(limits.maxAnisotropy()).isEqualTo(ANISOTROPY);
        assertThat(limits.minUniformOffsetAlignment()).isEqualTo(ALIGNMENT);
        assertThat(limits.maxTextureSize()).isEqualTo(TEXTURE_SIZE);
        assertThat(limits.maxMemoryAllocationSize()).isEqualTo(WebGl2Limits.MAX_ALLOCATION);
        assertThat(limits.maxMultiDrawDirectInterleavedDrawCount()).isZero();
        assertThat(limits.maxDrawIndirectDrawCount()).isEqualTo(WebGl2Limits.MAX_INDIRECT_DRAWS);
        assertThat(limits.maxTexelBufferElements()).isEqualTo(TexelBuffers.WIDTH * TEXTURE_SIZE);
    }

    @Test
    void noIndirectDrawsWithoutMultiDraw() {
        // The game's RenderSystem.isMultidrawIndirectAvailable() reads this field.
        assertThat(WebGl2Limits.of(ANISOTROPY, ALIGNMENT, TEXTURE_SIZE, false).maxDrawIndirectDrawCount())
                .isZero();
    }

    @Test
    void texelBuffersFitTheTerrainsLargestHeapOnEveryDevice() {
        // 2048 is the smallest MAX_TEXTURE_SIZE WebGL2 allows; SectionRenderDispatcher sizes its
        // heaps (up to 64 MB, TerrainHeaps) to this many 16-byte terrain texels at most.
        DeviceLimits limits = WebGl2Limits.of(1, ALIGNMENT, 2048, true);
        assertThat((long) limits.maxTexelBufferElements() * 16).isGreaterThanOrEqualTo(64L << 20);
    }

    @Test
    void texelElementsStayAnInt() {
        assertThat(TexelBuffers.maxElements(1 << 30)).isEqualTo(Integer.MAX_VALUE);
    }
}
