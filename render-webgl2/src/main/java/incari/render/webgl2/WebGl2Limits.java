package incari.render.webgl2;

import com.mojang.renderpearl.api.device.DeviceLimits;
import incari.render.webgl2.shaders.TexelBuffers;

/**
 * The limits the device reports, apart from the WebGL calls that read them so a JVM test can check
 * each lands in its own field: {@link DeviceLimits} is seven numbers in a row, and 26.4 reordered
 * them.
 */
final class WebGl2Limits {

    /** The memory the game may plan to allocate; it sizes large textures from this. Chromebooks share 4 GB. */
    static final long MAX_ALLOCATION = 512L * 1024 * 1024;

    /**
     * Sub-draws the game may put in one indirect draw; the render pass splits them as it needs. The
     * game draws a layer's sections in passes of at most this many ({@code ChunkSectionsToRender}).
     */
    static final int MAX_INDIRECT_DRAWS = 1 << 16;

    private WebGl2Limits() {}

    /**
     * @param multiDraw whether the device draws indirectly (WEBGL_multi_draw)
     */
    static DeviceLimits of(int maxAnisotropy, int uniformOffsetAlignment, int maxTextureSize, boolean multiDraw) {
        return new DeviceLimits(
                maxAnisotropy,
                uniformOffsetAlignment,
                maxTextureSize,
                MAX_ALLOCATION,
                // No direct interleaved multi-draws (DeviceFeatures.multiDrawDirectInterleaved), as
                // on the game's OpenGL backend.
                0,
                multiDraw ? MAX_INDIRECT_DRAWS : 0,
                // A texel buffer is a texture TexelBuffers.WIDTH wide (TexelBufferTexture), as high
                // as the device allows. The game sizes the terrain's heaps to fit this.
                TexelBuffers.maxElements(maxTextureSize));
    }
}
