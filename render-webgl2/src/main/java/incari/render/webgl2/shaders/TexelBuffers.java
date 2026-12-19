package incari.render.webgl2.shaders;

/**
 * How texel buffers are emulated (WebGL2 has none): a texel buffer uniform becomes a 2D texture
 * {@link #WIDTH} texels wide, element {@code i} at ({@code i % WIDTH}, {@code i / WIDTH}). The
 * build rewrites each {@code texelFetch} to that coordinate, and the device copies the buffer into
 * such a texture; both read the width from here. 2048 is the smallest {@code MAX_TEXTURE_SIZE}
 * WebGL2 allows, so the layout works on every device, and a power of two keeps the shader's
 * arithmetic to a mask and a shift.
 */
public final class TexelBuffers {

    public static final int WIDTH_SHIFT = 11;
    public static final int WIDTH = 1 << WIDTH_SHIFT;

    /** The most rectangles {@link #rectangles} splits a range into. */
    public static final int MAX_RECTANGLES = 3;

    private TexelBuffers() {}

    /** The rows a buffer of {@code elements} texels takes. */
    public static int rows(int elements) {
        return Math.max(1, (elements + WIDTH - 1) >> WIDTH_SHIFT);
    }

    /**
     * The most elements a texel buffer can have on a device whose textures are at most
     * {@code maxTextureSize} texels high: what the device reports as {@code maxTexelBufferElements}.
     */
    public static int maxElements(int maxTextureSize) {
        return (int) Math.min(Integer.MAX_VALUE, (long) WIDTH * maxTextureSize);
    }

    /**
     * Splits elements {@code first} to {@code first + count} into the rectangles of the texture
     * they cover, in order, so a range of the buffer is uploaded with a call per rectangle: the rest
     * of the first row, the whole rows after it, and the start of the last row. Writes each as x, y,
     * width, height into {@code out} (room for {@link #MAX_RECTANGLES}); returns how many. The
     * rectangles' elements follow each other in the buffer, so their bytes are one run.
     */
    public static int rectangles(int first, int count, int[] out) {
        if (count <= 0) {
            return 0;
        }
        int n = 0;
        int x = first & (WIDTH - 1);
        int y = first >>> WIDTH_SHIFT;
        int left = count;
        if (x != 0 || left < WIDTH) {
            // A partial first row: from x to the row's end, or less.
            int width = Math.min(WIDTH - x, left);
            n = put(out, n, x, y, width, 1);
            left -= width;
            y++;
        }
        int fullRows = left >>> WIDTH_SHIFT;
        if (fullRows > 0) {
            n = put(out, n, 0, y, WIDTH, fullRows);
            left -= fullRows << WIDTH_SHIFT;
            y += fullRows;
        }
        if (left > 0) {
            n = put(out, n, 0, y, left, 1);
        }
        return n;
    }

    private static int put(int[] out, int n, int x, int y, int width, int height) {
        int at = n * 4;
        out[at] = x;
        out[at + 1] = y;
        out[at + 2] = width;
        out[at + 3] = height;
        return n + 1;
    }
}
