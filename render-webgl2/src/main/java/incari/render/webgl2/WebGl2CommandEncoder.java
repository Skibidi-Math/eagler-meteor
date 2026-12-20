package incari.render.webgl2;

import static org.teavm.jso.webgl.WebGL2RenderingContext.COLOR;
import static org.teavm.jso.webgl.WebGL2RenderingContext.COLOR_BUFFER_BIT;
import static org.teavm.jso.webgl.WebGL2RenderingContext.DEPTH;
import static org.teavm.jso.webgl.WebGL2RenderingContext.DEPTH_BUFFER_BIT;
import static org.teavm.jso.webgl.WebGL2RenderingContext.DEPTH_STENCIL;
import static org.teavm.jso.webgl.WebGL2RenderingContext.DRAW_FRAMEBUFFER;
import static org.teavm.jso.webgl.WebGL2RenderingContext.NEAREST;
import static org.teavm.jso.webgl.WebGL2RenderingContext.PACK_ALIGNMENT;
import static org.teavm.jso.webgl.WebGL2RenderingContext.READ_FRAMEBUFFER;
import static org.teavm.jso.webgl.WebGL2RenderingContext.SCISSOR_TEST;
import static org.teavm.jso.webgl.WebGL2RenderingContext.STENCIL;
import static org.teavm.jso.webgl.WebGL2RenderingContext.UNPACK_ALIGNMENT;
import static org.teavm.jso.webgl.WebGL2RenderingContext.UNPACK_ROW_LENGTH;
import static org.teavm.jso.webgl.WebGL2RenderingContext.UNPACK_SKIP_PIXELS;
import static org.teavm.jso.webgl.WebGL2RenderingContext.UNPACK_SKIP_ROWS;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.buffers.TransientMemory;
import com.mojang.renderpearl.api.commands.GpuFence;
import com.mojang.renderpearl.api.commands.GpuQueryPool;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.backend.api.CommandEncoderBackend;
import com.mojang.renderpearl.backend.api.RenderPassBackend;
import java.nio.ByteBuffer;
import java.util.List;
import org.joml.Vector4fc;
import org.teavm.jso.webgl.WebGL2RenderingContext;

/**
 * Commands run as they're recorded: WebGL is an immediate API with one queue, so there's nothing
 * to batch until submit, which only recycles the frame's transient memory. The game's frontend
 * checks every argument before it gets here.
 *
 * <p>Copies that read from the GPU ({@code copyTextureToBuffer}) block on {@code readPixels}. The
 * game uses them for screenshots and map exports, not every frame; making them asynchronous
 * (pixel pack buffers and a fence) is left for later.
 */
final class WebGl2CommandEncoder implements CommandEncoderBackend {

    private final WebGl2Device device;
    private final WebGl2TransientMemory transientMemory;
    private final float[] clearColor = new float[4];
    private final float[] clearDepth = new float[1];
    private final int[] clearStencil = new int[1];

    WebGl2CommandEncoder(WebGl2Device device) {
        this.device = device;
        this.transientMemory = new WebGl2TransientMemory(device);
    }

    @Override
    public void submit() {
        transientMemory.release();
    }

    @Override
    public TransientMemory transientMemory() {
        return transientMemory;
    }

    @Override
    public RenderPassBackend createRenderPass(RenderPassDescriptor descriptor) {
        device.gpuTimer().frameWork();
        WebGL2RenderingContext gl = device.gl();
        List<RenderPassDescriptor.Attachment> attachments = descriptor.attachments();
        // The frontend checked that every attachment is the first one's size.
        GpuTextureView first = attachments.getFirst().textureView();
        int width = first.getWidth(0);
        int height = first.getHeight(0);

        // Clears and draws are limited to the render area; the viewport covers the whole target.
        var area = descriptor.renderArea();
        gl.enable(SCISSOR_TEST);
        gl.scissor(area.x(), area.y(), area.width(), area.height());
        SubpassClears clears = device.subpassClears(descriptor.layout());
        for (int index : clears.undrawn()) {
            // No subpass draws into it, so no subpass framebuffer has it: cleared alone.
            RenderPassDescriptor.Attachment attachment = attachments.get(index);
            RenderPassDescriptor.Attachment.ClearValue clear = attachment.clearValue();
            if (clear != null) {
                WebGl2TextureView view = (WebGl2TextureView) attachment.textureView();
                device.framebuffers().bindSingle(DRAW_FRAMEBUFFER, view.glTexture(), view.baseMipLevel());
                if (view.texture().getFormat().hasColorAspect()) {
                    clearColor(0, clear);
                } else {
                    clearDepthStencil(view.texture().getFormat(), clear);
                }
            }
        }
        gl.viewport(0, 0, width, height);
        WebGl2RenderPass pass = new WebGl2RenderPass(device, this, descriptor.layout(), clears, attachments, area);
        beginSubpass(pass, 0);
        return pass;
    }

    /**
     * Draws into a subpass's attachments from now on, clearing those it's the first to draw into
     * ({@link SubpassClears}). WebGL2 has no subpasses: each is drawn into its own framebuffer, of
     * that subpass's color and depth attachments only, as the game's OpenGL backend does. An input
     * attachment is read as a texture ({@code texelFetch(.., gl_FragCoord)}, as SPIRV-Cross writes
     * {@code subpassLoad}), which is no feedback loop: a subpass never also draws into what it
     * reads.
     *
     * <p>Store ops aren't passed on ({@code invalidateFramebuffer}): the game's only attachments
     * it doesn't store (OIT's) are read by later subpasses, so they must be kept past their own
     * subpass, and by the pass's end they're in no bound framebuffer.
     */
    void beginSubpass(WebGl2RenderPass pass, int index) {
        RenderPassLayout.Subpass subpass = pass.layout().subpass(index);
        List<RenderPassDescriptor.Attachment> attachments = pass.attachments();
        device.framebuffers().bindSubpass(subpass, attachments);
        SubpassClears clears = pass.clears();
        int[] colors = clears.colors(index);
        int depth = clears.depth(index);
        boolean scissored = false;
        for (int i = 0; i < colors.length; i += 2) {
            RenderPassDescriptor.Attachment.ClearValue clear =
                    attachments.get(colors[i]).clearValue();
            if (clear != null) {
                scissored = clearArea(pass, index, scissored);
                clearColor(colors[i + 1], clear);
            }
        }
        if (depth != RenderPassLayout.ATTACHMENT_UNUSED) {
            RenderPassDescriptor.Attachment attachment = attachments.get(depth);
            RenderPassDescriptor.Attachment.ClearValue clear = attachment.clearValue();
            if (clear != null) {
                scissored = clearArea(pass, index, scissored);
                clearDepthStencil(attachment.textureView().texture().getFormat(), clear);
            }
        }
        if (scissored) {
            pass.restoreScissor();
        }
    }

    /**
     * Limits a clear to the pass's render area: in a later subpass the game may have scissored
     * since; the first subpass starts with the area (see {@link #createRenderPass}). True once set.
     */
    private boolean clearArea(WebGl2RenderPass pass, int subpass, boolean already) {
        if (subpass == 0 || already) {
            return already;
        }
        var area = pass.area();
        device.gl().scissor(area.x(), area.y(), area.width(), area.height());
        return true;
    }

    /** Clears draw buffer {@code drawBuffer} of the bound draw framebuffer to the clear's color. */
    private void clearColor(int drawBuffer, RenderPassDescriptor.Attachment.ClearValue clear) {
        device.state().colorMask(15);
        device.gl().clearBufferfv(COLOR, drawBuffer, rgba(clear.color()));
    }

    /** Clears the bound draw framebuffer's depth and stencil, as far as {@code format} has them. */
    private void clearDepthStencil(GpuFormat format, RenderPassDescriptor.Attachment.ClearValue clear) {
        WebGL2RenderingContext gl = device.gl();
        if (format.hasDepthAspect() && format.hasStencilAspect()) {
            device.state().depthMask(true);
            gl.stencilMask(0xFF);
            gl.clearBufferfi(DEPTH_STENCIL, 0, clear.depth(), clear.stencil());
        } else if (format.hasDepthAspect()) {
            device.state().depthMask(true);
            gl.clearBufferfv(DEPTH, 0, depth(clear.depth()));
        } else {
            gl.stencilMask(0xFF);
            gl.clearBufferiv(STENCIL, 0, stencil(clear.stencil()));
        }
    }

    @Override
    public void submitRenderPass() {
        // Nothing to end: the pass's commands ran as they came.
    }

    @Override
    public void clearColorTexture(GpuTexture colorTexture, Vector4fc color) {
        device.gpuTimer().frameWork();
        WebGl2Texture texture = (WebGl2Texture) colorTexture;
        for (int level = 0; level < texture.getMipLevels(); level++) {
            device.framebuffers().bindSingle(DRAW_FRAMEBUFFER, texture, level);
            prepareFullClear(true, false);
            device.gl().clearBufferfv(COLOR, 0, rgba(color));
        }
    }

    @Override
    public void clearColorAndDepthTextures(
            GpuTexture colorTexture, Vector4fc color, GpuTexture depthTexture, double clearDepth) {
        clearColorTexture(colorTexture, color);
        clearDepthTexture(depthTexture, clearDepth);
    }

    @Override
    public void clearDepthTexture(GpuTexture depthTexture, double clearDepth) {
        device.gpuTimer().frameWork();
        WebGl2Texture texture = (WebGl2Texture) depthTexture;
        for (int level = 0; level < texture.getMipLevels(); level++) {
            device.framebuffers().bindSingle(DRAW_FRAMEBUFFER, texture, level);
            prepareFullClear(false, true);
            device.gl().clearBufferfv(DEPTH, 0, depth((float) clearDepth));
        }
    }

    @Override
    public void clearStencilTexture(GpuTexture stencilTexture, byte clearStencil) {
        device.gpuTimer().frameWork();
        WebGl2Texture texture = (WebGl2Texture) stencilTexture;
        for (int level = 0; level < texture.getMipLevels(); level++) {
            device.framebuffers().bindSingle(DRAW_FRAMEBUFFER, texture, level);
            device.gl().disable(SCISSOR_TEST);
            device.gl().stencilMask(0xFF);
            device.gl().clearBufferiv(STENCIL, 0, stencil(clearStencil));
        }
    }

    private void prepareFullClear(boolean color, boolean depth) {
        device.gl().disable(SCISSOR_TEST);
        if (color) {
            device.state().colorMask(15);
        }
        if (depth) {
            device.state().depthMask(true);
        }
    }

    @Override
    public void writeToBuffer(GpuBufferSlice destination, ByteBuffer data) {
        ((WebGl2Buffer) destination.buffer()).write(Math.toIntExact(destination.offset()), data);
    }

    @Override
    public void copyToBuffer(GpuBufferSlice source, GpuBufferSlice target) {
        // The game's copy of a buffer that keeps one is current: the copy happens there and is
        // uploaded (or uploaded straight from it, into a buffer that keeps none).
        WebGl2Buffer from = (WebGl2Buffer) source.buffer();
        WebGl2Buffer to = (WebGl2Buffer) target.buffer();
        to.copyFrom(
                Math.toIntExact(target.offset()),
                from,
                Math.toIntExact(source.offset()),
                Math.toIntExact(source.length()));
    }

    @Override
    public void writeToTexture(
            GpuTexture destination,
            ByteBuffer source,
            int mipLevel,
            int depthOrLayer,
            int destX,
            int destY,
            int width,
            int height) {
        WebGl2Texture texture = (WebGl2Texture) destination;
        GlFormats.TextureFormat format = texture.glFormat();
        WebGL2RenderingContext gl = device.gl();
        device.bindTextureForUpdate(texture.target(), texture.handle());
        int length = width * height * destination.getFormat().blockSize();
        setUnpack(1, 0, 0, 0);
        device.staging()
                .texSubImage2D(
                        gl,
                        texture.imageTarget(depthOrLayer),
                        mipLevel,
                        destX,
                        destY,
                        width,
                        height,
                        format.format(),
                        format.type(),
                        source,
                        source.position(),
                        length);
    }

    @Override
    public void copyBufferToTexture(
            GpuBufferSlice source,
            int sourceX,
            int sourceY,
            int sourceWidth,
            int sourceHeight,
            GpuTexture destination,
            int destinationX,
            int destinationY,
            int copyWidth,
            int copyHeight,
            int mipLevel,
            int arrayLayer) {
        WebGl2Texture texture = (WebGl2Texture) destination;
        GlFormats.TextureFormat format = texture.glFormat();
        WebGl2Buffer buffer = (WebGl2Buffer) source.buffer();
        int blockSize = destination.getFormat().blockSize();
        // Only the rows the copy reads, from its first row; the unpack skips pick the rectangle out.
        int firstByte = Math.toIntExact(source.offset()) + sourceY * sourceWidth * blockSize;
        int length = (copyHeight - 1) * sourceWidth * blockSize + (sourceX + copyWidth) * blockSize;
        device.bindTextureForUpdate(texture.target(), texture.handle());
        setUnpack(1, sourceWidth, sourceX, 0);
        device.staging()
                .texSubImage2D(
                        device.gl(),
                        texture.imageTarget(arrayLayer),
                        mipLevel,
                        destinationX,
                        destinationY,
                        copyWidth,
                        copyHeight,
                        format.format(),
                        format.type(),
                        buffer.memory(),
                        firstByte,
                        length);
        setUnpack(1, 0, 0, 0);
    }

    private void setUnpack(int alignment, int rowLength, int skipPixels, int skipRows) {
        WebGL2RenderingContext gl = device.gl();
        gl.pixelStorei(UNPACK_ALIGNMENT, alignment);
        gl.pixelStorei(UNPACK_ROW_LENGTH, rowLength);
        gl.pixelStorei(UNPACK_SKIP_PIXELS, skipPixels);
        gl.pixelStorei(UNPACK_SKIP_ROWS, skipRows);
    }

    @Override
    public void copyTextureToBuffer(
            GpuTexture source, GpuBuffer destination, long offset, int mipLevel, int x, int y, int width, int height) {
        WebGl2Texture texture = (WebGl2Texture) source;
        GlFormats.TextureFormat format = texture.glFormat();
        WebGl2Buffer buffer = (WebGl2Buffer) destination;
        int length = width * height * source.getFormat().blockSize();
        device.framebuffers().bindSingle(READ_FRAMEBUFFER, texture, mipLevel);
        device.gl().pixelStorei(PACK_ALIGNMENT, 1);
        device.gl()
                .readPixels(
                        x,
                        y,
                        width,
                        height,
                        format.format(),
                        format.type(),
                        device.staging().scratch(length, format.type()));
        device.staging().readBack(buffer.memory(), Math.toIntExact(offset), length);
        // readPixels waited for the GPU, so the data is there now, before any fence is asked.
        buffer.upload(Math.toIntExact(offset), length);
    }

    @Override
    public void copyTextureToTexture(
            GpuTexture source,
            GpuTexture destination,
            int mipLevel,
            int destX,
            int destY,
            int sourceX,
            int sourceY,
            int width,
            int height) {
        WebGL2RenderingContext gl = device.gl();
        device.framebuffers().bindSingle(READ_FRAMEBUFFER, (WebGl2Texture) source, mipLevel);
        device.framebuffers().bindSingle(DRAW_FRAMEBUFFER, (WebGl2Texture) destination, mipLevel);
        gl.disable(SCISSOR_TEST);
        int mask = source.getFormat().hasColorAspect() ? COLOR_BUFFER_BIT : DEPTH_BUFFER_BIT;
        gl.blitFramebuffer(
                sourceX,
                sourceY,
                sourceX + width,
                sourceY + height,
                destX,
                destY,
                destX + width,
                destY + height,
                mask,
                NEAREST);
    }

    @Override
    public GpuFence createFence() {
        // Every command has run by the time the game could wait: see readPixels above.
        return new GpuFence() {
            @Override
            public void close() {}

            @Override
            public boolean awaitCompletion(long timeoutNS) {
                return true;
            }
        };
    }

    @Override
    public void writeTimestamp(GpuQueryPool pool, int index) {
        // WebGL2's timer queries (EXT_disjoint_timer_query_webgl2) are off in most browsers.
    }

    private float[] depth(float value) {
        clearDepth[0] = value;
        return clearDepth;
    }

    private int[] stencil(byte value) {
        clearStencil[0] = value & 0xFF;
        return clearStencil;
    }

    private float[] rgba(Vector4fc color) {
        clearColor[0] = color.x();
        clearColor[1] = color.y();
        clearColor[2] = color.z();
        clearColor[3] = color.w();
        return clearColor;
    }
}
