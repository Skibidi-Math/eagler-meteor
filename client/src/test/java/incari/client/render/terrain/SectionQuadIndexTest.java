package incari.client.render.terrain;

import static org.assertj.core.api.Assertions.assertThat;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/** {@link SectionQuadIndex} numbers a section's quads as the game's value-keyed table does. */
class SectionQuadIndexTest {

    private static final BakedQuad.MaterialInfo MATERIAL =
            new BakedQuad.MaterialInfo(null, null, null, null, null, -1, null, 0);

    @Test
    void numbersModelAndFluidQuadsAsTheGame() {
        // Baked model quads, each object written many times, and fluid quads made anew for every
        // face, many equal to each other.
        List<BakedQuad> models = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            models.add(quad(i, MATERIAL));
        }
        Random random = new Random(2026);
        List<BakedQuad> written = new ArrayList<>();
        for (int face = 0; face < 5000; face++) {
            written.add(
                    random.nextInt(4) == 0 ? quad(random.nextInt(6), null) : models.get(random.nextInt(models.size())));
        }
        assertThat(numbers(new SectionQuadIndex(), written)).isEqualTo(numbers(gameTable(), written));
    }

    @Test
    void keepsEqualModelQuadObjectsApart() {
        BakedQuad a = quad(7, MATERIAL);
        BakedQuad b = quad(7, MATERIAL);
        assertThat(a).isEqualTo(b);
        // The game shares one entry; this keeps two, with the same corners and UVs.
        assertThat(numbers(gameTable(), List.of(a, b, a))).containsExactly(0, 0, 0);
        assertThat(numbers(new SectionQuadIndex(), List.of(a, b, a))).containsExactly(0, 1, 0);
    }

    private static Object2IntMap<BakedQuad> gameTable() {
        Object2IntMap<BakedQuad> table = new Object2IntOpenHashMap<>();
        table.defaultReturnValue(-1);
        return table;
    }

    /** Each face's table index, registered as the game's builder does. */
    private static List<Integer> numbers(Object2IntMap<BakedQuad> table, List<BakedQuad> faces) {
        List<Integer> numbers = new ArrayList<>();
        int size = 0;
        for (BakedQuad quad : faces) {
            int existing = table.putIfAbsent(quad, size);
            if (existing != -1) {
                numbers.add(existing);
            } else {
                numbers.add(size++);
            }
        }
        return numbers;
    }

    private static BakedQuad quad(int shape, BakedQuad.@Nullable MaterialInfo material) {
        float y = shape / 16.0F;
        return new BakedQuad(
                new Vector3f(0, y, 0),
                new Vector3f(0, y, 1),
                new Vector3f(1, y, 1),
                new Vector3f(1, y, 0),
                shape,
                shape + 1L,
                shape + 2L,
                shape + 3L,
                Direction.UP,
                material);
    }
}
