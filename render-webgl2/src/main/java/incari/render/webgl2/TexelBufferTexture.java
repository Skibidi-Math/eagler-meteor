package incari.render.webgl2;

import static org.teavm.jso.webgl.WebGL2RenderingContext.COLOR_ATTACHMENT0;
import static org.teavm.jso.webgl.WebGL2RenderingContext.INT;
import static org.teavm.jso.webgl.WebGL2RenderingContext.NEAREST;
import static org.teavm.jso.webgl.WebGL2RenderingContext.PACK_ALIGNMENT;
import static org.teavm.jso.webgl.WebGL2RenderingContext.PIXEL_UNPACK_BUFFER;
import static org.teavm.jso.webgl.WebGL2RenderingContext.READ_FRAMEBUFFER;
import static org.teavm.jso.webgl.WebGL2RenderingContext.RGBA;
import static org.teavm.jso.webgl.WebGL2RenderingContext.RGBA_INTEGER;
import static org.teavm.jso.webgl.WebGL2RenderingContext.TEXTURE_2D;
import static org.teavm.jso.webgl.WebGL2RenderingContext.TEXTURE_MAG_FILTER;
import static org.teavm.jso.webgl.WebGL2RenderingContext.TEXTURE_MIN_FILTER;
import static org.teavm.jso.webgl.WebGL2RenderingContext.UNPACK_ROW_LENGTH;
import static org.teavm.jso.webgl.WebGL2RenderingContext.UNSIGNED_BYTE;
import static org.teavm.jso.webgl.WebGL2RenderingContext.UNSIGNED_INT;

import com.mojang.renderpearl.api.GpuFormat;
import incari.render.webgl2.shaders.TexelBuffers;
import java.nio.ByteBuffer;
import org.teavm.jso.webgl.WebGL2RenderingContext;
import org.teavm.jso.webgl.WebGLBuffer;
import org.teavm.jso.webgl.WebGLFramebuffer;
import org.teavm.jso.webgl.WebGLTexture;

/**
 * A texel buffer emulated as a 2D texture (WebGL2 has no texel buffers): the buffer's elements
 * row by row, {@link TexelBuffers#WIDTH} to a row, which is how the build rewrote the shaders'
 * {@code texelFetch} calls. The buffer sends each range it's written as it's written, in at most
 * {@link TexelBuffers#MAX_RECTANGLES} uploads ({@link TexelBuffers#rectangles}), so drawing never
 * uploads: the terrain's heaps are tens of megabytes, and the whole texture again at the first draw
 * after any section changed cost more than the sections did.
 */
final class TexelBufferTexture {

    private final WebGl2Device device;
    private final WebGLTexture handle;
    private final GpuFormat format;
    private final GlFormats.TextureFormat glFormat;
    private final int elements;
    /** {@link TexelBuffers#rectangles}' output; reused, as the upload path doesn't allocate. */
    private final int[] rectangles = new int[TexelBuffers.MAX_RECTANGLES * 4];

    TexelBufferTexture(WebGl2Device device, GpuFormat format, long bufferSize) {
        GlFormats.TextureFormat texture = GlFormats.texture(format);
        if (texture == null) {
            throw new UnsupportedOperationException("WebGL2 has no " + format + " textures for a texel buffer");
        }
        this.device = device;
        this.format = format;
        this.glFormat = texture;
        this.elements = Math.toIntExact(bufferSize / format.blockSize());
        WebGL2RenderingContext gl = device.gl();
        handle = gl.createTexture();
        device.bindTextureForUpdate(TEXTURE_2D, handle);
        gl.texStorage2D(TEXTURE_2D, 1, texture.internalFormat(), TexelBuffers.WIDTH, TexelBuffers.rows(elements));
        // Integer textures can only be sampled with nearest filtering; texelFetch ignores it anyway.
        gl.texParameteri(TEXTURE_2D, TEXTURE_MIN_FILTER, NEAREST);
        gl.texParameteri(TEXTURE_2D, TEXTURE_MAG_FILTER, NEAREST);
    }

    GpuFormat format() {
        return format;
    }

    WebGLTexture handle() {
        return handle;
    }

    /** The bytes the texture holds: its elements', which may be a few less than the buffer's. */
    int byteSize() {
        return elements * format.blockSize();
    }

    /** Whether a range of bytes starts and ends on an element. */
    boolean aligned(int offset, int length) {
        int blockSize = format.blockSize();
        return offset % blockSize == 0 && length % blockSize == 0;
    }

    /**
     * Uploads {@code length} bytes of {@code source} from {@code sourceOffset}, the buffer's bytes
     * from {@code offset} on; both on an element ({@link #aligned}).
     */
    void write(int offset, ByteBuffer source, int sourceOffset, int length) {
        int count = clampedElements(offset, length);
        if (count <= 0) {
            return;
        }
        WebGL2RenderingContext gl = device.gl();
        device.bindTextureForUpdate(TEXTURE_2D, handle);
        gl.pixelStorei(UNPACK_ROW_LENGTH, 0);
        int blockSize = format.blockSize();
        int n = TexelBuffers.rectangles(offset / blockSize, count, rectangles);
        int from = sourceOffset;
        for (int i = 0; i < n * 4; i += 4) {
            int bytes = rectangles[i + 2] * rectangles[i + 3] * blockSize;
            device.staging()
                    .texSubImage2D(
                            gl,
                            TEXTURE_2D,
                            0,
                            rectangles[i],
                            rectangles[i + 1],
                            rectangles[i + 2],
                            rectangles[i + 3],
                            glFormat.format(),
                            glFormat.type(),
                            source,
                            from,
                            bytes);
            from += bytes;
        }
    }

    /**
     * Copies {@code length} bytes of the WebGL buffer {@code source} from {@code sourceOffset} in,
     * the buffer's bytes from {@code offset} on, on the GPU (a pixel unpack buffer); both on an
     * element.
     */
    void copyFrom(int offset, WebGLBuffer source, int sourceOffset, int length) {
        int count = clampedElements(offset, length);
        if (count <= 0) {
            return;
        }
        WebGL2RenderingContext gl = device.gl();
        device.bindTextureForUpdate(TEXTURE_2D, handle);
        gl.pixelStorei(UNPACK_ROW_LENGTH, 0);
        gl.bindBuffer(PIXEL_UNPACK_BUFFER, source);
        int blockSize = format.blockSize();
        int n = TexelBuffers.rectangles(offset / blockSize, count, rectangles);
        int from = sourceOffset;
        for (int i = 0; i < n * 4; i += 4) {
            WebGl.texSubImage2DFromBuffer(
                    gl,
                    TEXTURE_2D,
                    rectangles[i],
                    rectangles[i + 1],
                    rectangles[i + 2],
                    rectangles[i + 3],
                    glFormat.format(),
                    glFormat.type(),
                    from);
            from += rectangles[i + 2] * rectangles[i + 3] * blockSize;
        }
        // Every other upload reads from linear memory, which it can't while an unpack buffer is bound.
        gl.bindBuffer(PIXEL_UNPACK_BUFFER, null);
    }

    /**
     * Reads the contents back into {@code target} from 0 (a wait for the GPU). Only for something
     * that asks for the contents of a buffer that kept no copy, which nothing in the game does;
     * only where WebGL2 promises {@code readPixels} reads the format as it's stored.
     */
    void readInto(ByteBuffer target) {
        if (!readable()) {
            throw new UnsupportedOperationException("Can't read a " + format + " texel buffer back from WebGL2");
        }
        WebGL2RenderingContext gl = device.gl();
        int rows = TexelBuffers.rows(elements);
        int length = rows * TexelBuffers.WIDTH * format.blockSize();
        WebGLFramebuffer framebuffer = gl.createFramebuffer();
        gl.bindFramebuffer(READ_FRAMEBUFFER, framebuffer);
        gl.framebufferTexture2D(READ_FRAMEBUFFER, COLOR_ATTACHMENT0, TEXTURE_2D, handle, 0);
        gl.pixelStorei(PACK_ALIGNMENT, 1);
        gl.readPixels(
                0,
                0,
                TexelBuffers.WIDTH,
                rows,
                glFormat.format(),
                glFormat.type(),
                device.staging().scratch(length, glFormat.type()));
        gl.bindFramebuffer(READ_FRAMEBUFFER, null);
        gl.deleteFramebuffer(framebuffer);
        device.staging().readBack(target, 0, Math.min(byteSize(), target.capacity()));
    }

    /** Whether the format is one WebGL2 always reads back as it's stored: four channels of bytes or 32-bit integers. */
    private boolean readable() {
        int read = glFormat.format();
        int type = glFormat.type();
        return (read == RGBA && type == UNSIGNED_BYTE)
                || (read == RGBA_INTEGER && (type == UNSIGNED_INT || type == INT));
    }

    /** The elements of a byte range on an element that the texture holds. */
    private int clampedElements(int offset, int length) {
        int blockSize = format.blockSize();
        int first = offset / blockSize;
        return Math.min(length / blockSize, elements - first);
    }

    void close() {
        device.gl().deleteTexture(handle);
    }
}
