package incari.render.webgl2.shaders;

import static incari.render.webgl2.shaders.TexelBuffers.WIDTH;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** How a range of a texel buffer splits into the rectangles of its texture. */
class TexelBuffersTest {

    private static int[] split(int first, int count) {
        int[] out = new int[TexelBuffers.MAX_RECTANGLES * 4];
        int n = TexelBuffers.rectangles(first, count, out);
        return Arrays.copyOf(out, n * 4);
    }

    @Test
    void withinOneRow() {
        assertThat(split(5, 3)).containsExactly(5, 0, 3, 1);
        assertThat(split(WIDTH + 7, 10)).containsExactly(7, 1, 10, 1);
    }

    @Test
    void wholeRows() {
        assertThat(split(0, WIDTH)).containsExactly(0, 0, WIDTH, 1);
        assertThat(split(2 * WIDTH, 3 * WIDTH)).containsExactly(0, 2, WIDTH, 3);
    }

    @Test
    void partialFirstAndLastRows() {
        assertThat(split(WIDTH - 2, 2 + WIDTH * 2 + 5)).containsExactly(WIDTH - 2, 0, 2, 1, 0, 1, WIDTH, 2, 0, 3, 5, 1);
    }

    @Test
    void endingOnARowsEnd() {
        assertThat(split(10, WIDTH - 10)).containsExactly(10, 0, WIDTH - 10, 1);
        assertThat(split(10, 2 * WIDTH - 10)).containsExactly(10, 0, WIDTH - 10, 1, 0, 1, WIDTH, 1);
    }

    @Test
    void startingOnARowEndingPartway() {
        assertThat(split(WIDTH, WIDTH + 1)).containsExactly(0, 1, WIDTH, 1, 0, 2, 1, 1);
    }

    @Test
    void nothing() {
        assertThat(split(100, 0)).isEmpty();
    }

    /** Every range: its rectangles cover exactly its elements, in the buffer's order. */
    @Test
    void rectanglesCoverTheRangeInOrder() {
        Random random = new Random(26_4);
        for (int trial = 0; trial < 2000; trial++) {
            int first = random.nextInt(5 * WIDTH);
            int count = random.nextInt(4 * WIDTH) + 1;
            int[] rects = split(first, count);
            assertThat(rects.length / 4).isBetween(1, TexelBuffers.MAX_RECTANGLES);
            int next = first;
            for (int i = 0; i < rects.length; i += 4) {
                int x = rects[i];
                int y = rects[i + 1];
                int width = rects[i + 2];
                int height = rects[i + 3];
                assertThat(x + width).isLessThanOrEqualTo(WIDTH);
                assertThat(height == 1 || (x == 0 && width == WIDTH)).isTrue();
                assertThat(y * WIDTH + x).isEqualTo(next);
                next += width * height;
            }
            assertThat(next).isEqualTo(first + count);
        }
    }

    @Test
    void rowsHoldEveryElement() {
        assertThat(TexelBuffers.rows(0)).isEqualTo(1);
        assertThat(TexelBuffers.rows(WIDTH)).isEqualTo(1);
        assertThat(TexelBuffers.rows(WIDTH + 1)).isEqualTo(2);
    }
}
