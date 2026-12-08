package incari.client.world;

import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.op.upscale.PolymorphicUpscaler;
import net.minecraft.world.level.levelgen.densityfunction.op.upscale.Upscaler;

/**
 * An upscaled density function's value at one block, worked out without the two arrays 26.4's
 * {@code PolymorphicUpscaler.upscaleValue} makes per call. That is the path every single-block
 * sample of an interpolated density function takes ({@code UpscaleFunction}'s {@code
 * sampleValue}: the surface's density checks off their prefilled volume, structures' height
 * probes), and on the desktop the game's monomorphizer turns the polymorphic upscaler into a class
 * per parameter set the JIT can flatten; in the browser no classes can be made at run time
 * ({@code RuntimeClasses}), so every call took the allocating path as written.
 *
 * <p>The value is the same float, bit for bit: each axis's weights are applied to the same
 * samples in the same order (x first, then z, then y, each weighted sum left to right), only the
 * intermediate sums stay in locals instead of arrays. Java and WebAssembly both round every float
 * operation to 32 bits, so where the sums are kept doesn't change them.
 */
public final class Upscales {

    private static boolean enabled;

    private Upscales() {}

    /** Off unless the page turns it on ({@code ?upscales=game} leaves it off, to compare). */
    public static void setEnabled(boolean on) {
        enabled = on;
    }

    /** Whether {@link #value} answers for the game's upscaler (the hook's test). */
    public static boolean enabled() {
        return enabled;
    }

    /**
     * Hook ({@code PolymorphicUpscaler.upscaleValue}, after it checks the buffer's size): the value at
     * the block {@code xInCell}, {@code yInCell}, {@code zInCell} of the cell whose samples {@code
     * cellBuffer} holds, x-major then z then y. Hot path, doesn't allocate.
     */
    public static float value(
            PolymorphicUpscaler upscaler, int xInCell, int yInCell, int zInCell, DensityBuffer cellBuffer) {
        float[] samples = cellBuffer.asArrayUnsafe();
        Upscaler.Coefficients x = upscaler.coefficientsX()[xInCell];
        Upscaler.Coefficients y = upscaler.coefficientsY()[yInCell];
        Upscaler.Coefficients z = upscaler.coefficientsZ()[zInCell];
        int strideX = upscaler.sampleStrideX();
        // Within the x-weighted samples, z steps by a column of y samples.
        int strideZ = upscaler.sampleStrideZ();
        int countY = weights(y);
        if (countY < 0 || weights(z) < 0 || weights(x) < 0) {
            return slowValue(x, y, z, samples, strideX, strideZ, upscaler.sampleStrideY());
        }
        int strideY = upscaler.sampleStrideY();
        float v0 = alongZ(x, z, samples, 0, strideX, strideZ);
        if (countY == 1) {
            return v0;
        }
        float v1 = alongZ(x, z, samples, strideY, strideX, strideZ);
        if (countY == 2) {
            Upscaler.Coefficients.Linear linear = (Upscaler.Coefficients.Linear) y;
            return linear.c1() * v0 + linear.c2() * v1;
        }
        float v2 = alongZ(x, z, samples, 2 * strideY, strideX, strideZ);
        float v3 = alongZ(x, z, samples, 3 * strideY, strideX, strideZ);
        Upscaler.Coefficients.Cubic cubic = (Upscaler.Coefficients.Cubic) y;
        return cubic.c1() * v0 + cubic.c2() * v1 + cubic.c3() * v2 + cubic.c4() * v3;
    }

    /** The x-then-z-weighted sample of the y offset {@code y}. */
    private static float alongZ(
            Upscaler.Coefficients x, Upscaler.Coefficients z, float[] samples, int y, int strideX, int strideZ) {
        float v0 = x.multiply(samples, y, strideX);
        if (z instanceof Upscaler.Coefficients.Nearest) {
            return v0;
        }
        float v1 = x.multiply(samples, y + strideZ, strideX);
        if (z instanceof Upscaler.Coefficients.Linear linear) {
            return linear.c1() * v0 + linear.c2() * v1;
        }
        float v2 = x.multiply(samples, y + 2 * strideZ, strideX);
        float v3 = x.multiply(samples, y + 3 * strideZ, strideX);
        Upscaler.Coefficients.Cubic cubic = (Upscaler.Coefficients.Cubic) z;
        return cubic.c1() * v0 + cubic.c2() * v1 + cubic.c3() * v2 + cubic.c4() * v3;
    }

    /** How many samples the weights take (1, 2 or 4), or -1 for a kind this doesn't know. */
    private static int weights(Upscaler.Coefficients coefficients) {
        if (coefficients instanceof Upscaler.Coefficients.Nearest) {
            return 1;
        }
        if (coefficients instanceof Upscaler.Coefficients.Linear) {
            return 2;
        }
        if (coefficients instanceof Upscaler.Coefficients.Cubic) {
            return 4;
        }
        return -1;
    }

    /** Weights of a kind not known here: the same sums through arrays, as the game does them. */
    private static float slowValue(
            Upscaler.Coefficients x,
            Upscaler.Coefficients y,
            Upscaler.Coefficients z,
            float[] samples,
            int strideX,
            int strideZ,
            int strideY) {
        float[] alongX = new float[strideX];
        for (int i = 0; i < strideX; i++) {
            alongX[i] = x.multiply(samples, i, strideX);
        }
        float[] alongXz = new float[strideZ];
        for (int i = 0; i < strideZ; i++) {
            alongXz[i] = z.multiply(alongX, i, strideZ);
        }
        return y.multiply(alongXz, 0, strideY);
    }
}
