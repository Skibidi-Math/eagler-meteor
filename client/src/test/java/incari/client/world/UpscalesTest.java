package incari.client.world;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Random;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.op.upscale.PolymorphicUpscaler;
import net.minecraft.world.level.levelgen.densityfunction.op.upscale.UpscaleFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.upscale.Upscaler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * {@link Upscales} gives the game's upscaled value bit for bit: every mode on every axis, cell
 * sizes the vanilla density functions use and odd ones, every block of the cell, random samples
 * across a wide range (and some exact zeros and negatives).
 */
class UpscalesTest {

    private static final int[] CELL_SIZES = {1, 2, 3, 4, 8, 16};

    @AfterEach
    void off() {
        Upscales.setEnabled(false);
    }

    @Test
    void sameFloatsAsTheGame() {
        Random random = new Random(26_4L);
        long compared = 0;
        for (UpscaleFunction.Mode modeX : UpscaleFunction.Mode.values()) {
            for (UpscaleFunction.Mode modeY : UpscaleFunction.Mode.values()) {
                for (UpscaleFunction.Mode modeZ : UpscaleFunction.Mode.values()) {
                    int sizeX = CELL_SIZES[random.nextInt(CELL_SIZES.length)];
                    int sizeY = CELL_SIZES[random.nextInt(CELL_SIZES.length)];
                    int sizeZ = CELL_SIZES[random.nextInt(CELL_SIZES.length)];
                    compared += compare(random, modeX, modeY, modeZ, sizeX, sizeY, sizeZ);
                }
            }
        }
        // The vanilla overworld's interpolations: 4/8/4 and 16/1/16, linear and stepped.
        UpscaleFunction.Mode linear = UpscaleFunction.Mode.INTERPOLATE_LINEAR;
        UpscaleFunction.Mode nearest = UpscaleFunction.Mode.NEAREST_NEIGHBOR;
        compared += compare(random, linear, linear, linear, 4, 8, 4);
        compared += compare(random, linear, nearest, linear, 16, 1, 16);
        compared += compare(random, linear, nearest, linear, 4, 8, 4);
        assertThat(compared).isGreaterThan(10_000);
    }

    private static long compare(
            Random random,
            UpscaleFunction.Mode modeX,
            UpscaleFunction.Mode modeY,
            UpscaleFunction.Mode modeZ,
            int sizeX,
            int sizeY,
            int sizeZ) {
        PolymorphicUpscaler upscaler =
                new PolymorphicUpscaler(new Upscaler.Parameters(modeX, modeY, modeZ, sizeX, sizeY, sizeZ));
        int samples = modeX.sampleCount() * modeY.sampleCount() * modeZ.sampleCount();
        long compared = 0;
        for (int round = 0; round < 4; round++) {
            DensityBuffer buffer = DensityBuffer.createUnpooled(samples);
            for (int i = 0; i < samples; i++) {
                buffer.set(i, sample(random));
            }
            for (int x = 0; x < sizeX; x++) {
                for (int y = 0; y < sizeY; y++) {
                    for (int z = 0; z < sizeZ; z++) {
                        Upscales.setEnabled(false);
                        float game = upscaler.upscaleValue(x, y, z, buffer);
                        Upscales.setEnabled(true);
                        float ours = upscaler.upscaleValue(x, y, z, buffer);
                        assertThat(Float.floatToRawIntBits(ours))
                                .as("%s/%s/%s %dx%dx%d at %d,%d,%d", modeX, modeY, modeZ, sizeX, sizeY, sizeZ, x, y, z)
                                .isEqualTo(Float.floatToRawIntBits(game));
                        compared++;
                    }
                }
            }
        }
        return compared;
    }

    private static float sample(Random random) {
        return switch (random.nextInt(8)) {
            case 0 -> 0.0F;
            case 1 -> -random.nextFloat();
            case 2 -> (float) random.nextGaussian() * 1.0e6F;
            default -> (float) random.nextGaussian() * 2.0F;
        };
    }
}
