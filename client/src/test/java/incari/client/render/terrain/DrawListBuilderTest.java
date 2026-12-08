package incari.client.render.terrain;

import static org.assertj.core.api.Assertions.assertThat;

import com.mojang.renderpearl.api.pipeline.IndexType;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * {@link DrawListBuilder} makes 26.4's terrain draw list as the game's level renderer does: the
 * same groups in the same order, the same commands, the same section entries, the same largest
 * sequential draw. The game's side here is a plain restatement of what its
 * {@code extractSectionDrawGroups} and {@code prepareChunkRendersIndirect} do: a map from a draw's
 * heaps to its group, an entry per drawn layer, the translucent layer's groups and draws reversed.
 */
class DrawListBuilderTest {

    private static final int LAYERS = 3;
    private static final int TRANSLUCENT = 2;
    private static final int TEXEL = 16;
    private static final int FACE = 32;

    /** One visible section's layer, as the section's mesh and the heaps describe it. */
    private record LayerDraw(
            int layer,
            Object vertexBuffer,
            long vertexOffset,
            @Nullable Object indexBuffer,
            long indexOffset,
            @Nullable IndexType indexType,
            int indexCount) {}

    private record Section(int x, int y, int z, float visibility, List<LayerDraw> layers) {}

    /** A group as the game hands it to the pass: its heaps and its commands' place. */
    private record DrawnGroup(
            int layer,
            Object vertexBuffer,
            @Nullable Object indexBuffer,
            @Nullable IndexType type,
            int offset,
            int count) {}

    /** Buffers compare by their bytes: wrapped whole, from 0. */
    private record Frame(List<DrawnGroup> groups, ByteBuffer commands, ByteBuffer sections, int largest) {}

    @Test
    void matchesTheGamesList() {
        Random random = new Random(26_04);
        DrawListBuilder<Object> builder = new DrawListBuilder<>(LAYERS, TRANSLUCENT);
        for (int frame = 0; frame < 200; frame++) {
            List<Section> sections = randomSections(random);
            boolean ordered = random.nextBoolean();
            assertThat(incari(builder, sections, ordered)).as("frame %d", frame).isEqualTo(game(sections, ordered));
        }
    }

    @Test
    void reversesTheTranslucentLayerOnlyWhenOrdered() {
        Object heap = new Object();
        Object indices = new Object();
        List<Section> sections = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            sections.add(new Section(
                    i * 16,
                    0,
                    0,
                    1.0F,
                    List.of(new LayerDraw(
                            TRANSLUCENT, heap, i * 1024L, indices, i * 64L, IndexType.SHORT, 6 * (i + 1)))));
        }
        DrawListBuilder<Object> builder = new DrawListBuilder<>(LAYERS, TRANSLUCENT);
        Frame ordered = incari(builder, sections, true);
        assertThat(ordered.groups()).hasSize(1);
        // Farthest (last visible) first: index counts 18, 12, 6.
        ByteBuffer commands = ordered.commands().order(ByteOrder.nativeOrder());
        assertThat(commands.getInt(0)).isEqualTo(18);
        assertThat(commands.getInt(16)).isEqualTo(2);
        assertThat(incari(builder, sections, true)).isEqualTo(game(sections, true));
        assertThat(incari(builder, sections, false)).isEqualTo(game(sections, false));
    }

    private static List<Section> randomSections(Random random) {
        // A few heaps per layer, as the game's terrain heaps grow; index heaps for sorted layers.
        Object[][] vertexHeaps = new Object[LAYERS][1 + random.nextInt(3)];
        Object[][] indexHeaps = new Object[LAYERS][1 + random.nextInt(2)];
        for (int l = 0; l < LAYERS; l++) {
            for (int h = 0; h < vertexHeaps[l].length; h++) {
                vertexHeaps[l][h] = new Object();
            }
            for (int h = 0; h < indexHeaps[l].length; h++) {
                indexHeaps[l][h] = new Object();
            }
        }
        List<Section> sections = new ArrayList<>();
        int count = random.nextInt(300);
        for (int s = 0; s < count; s++) {
            List<LayerDraw> layers = new ArrayList<>();
            for (int l = 0; l < LAYERS; l++) {
                if (random.nextInt(3) == 0) {
                    continue;
                }
                int faces = 1 + random.nextInt(5000);
                long vertexOffset = (long) random.nextInt(1 << 20) * TEXEL;
                Object vertexHeap = vertexHeaps[l][random.nextInt(vertexHeaps[l].length)];
                boolean sorted = l == TRANSLUCENT || random.nextInt(10) == 0;
                if (sorted) {
                    IndexType type = faces * 4 > 65535 ? IndexType.INT : IndexType.SHORT;
                    long indexOffset = (long) random.nextInt(1 << 16) * type.bytes;
                    layers.add(new LayerDraw(
                            l,
                            vertexHeap,
                            vertexOffset,
                            indexHeaps[l][random.nextInt(indexHeaps[l].length)],
                            indexOffset,
                            type,
                            faces * 6));
                } else {
                    layers.add(new LayerDraw(l, vertexHeap, vertexOffset, null, 0, null, faces * 6));
                }
            }
            sections.add(new Section(
                    random.nextInt(64) * 16 - 512,
                    random.nextInt(24) * 16 - 64,
                    random.nextInt(64) * 16 - 512,
                    random.nextFloat(),
                    layers));
        }
        return sections;
    }

    /** The list as {@code TerrainDrawLists} makes it, from each layer's kept draw. */
    private static Frame incari(DrawListBuilder<Object> builder, List<Section> sections, boolean ordered) {
        builder.begin();
        for (Section section : sections) {
            for (LayerDraw draw : section.layers()) {
                long faces = Long.divideUnsigned(draw.indexCount(), 6L);
                int entry = builder.section(
                        section.x(),
                        section.y(),
                        section.z(),
                        section.visibility(),
                        (int) Long.divideUnsigned(draw.vertexOffset(), TEXEL),
                        (int) Long.divideUnsigned(draw.vertexOffset() + faces * FACE, TEXEL));
                IndexType type = draw.indexType();
                if (draw.indexBuffer() == null) {
                    builder.sequential(draw.indexCount());
                }
                int firstIndex = type == null ? 0 : (int) (draw.indexOffset() / type.bytes);
                builder.group(draw.layer(), ordered, draw.vertexBuffer(), draw.indexBuffer(), type)
                        .add(draw.indexCount(), firstIndex, entry);
            }
        }
        ByteBuffer commands = ByteBuffer.allocate(builder.commandCount() * DrawListBuilder.COMMAND_BYTES)
                .order(ByteOrder.nativeOrder());
        List<DrawnGroup> groups = new ArrayList<>();
        for (int l = 0; l < builder.layerCount(); l++) {
            boolean reversed = builder.reversed(l, ordered);
            for (int i = 0; i < builder.groupCount(l); i++) {
                DrawListBuilder.Group<Object> group = builder.drawnGroup(l, i, ordered);
                groups.add(new DrawnGroup(
                        l,
                        group.vertexBuffer(),
                        group.indexBuffer(),
                        group.indexType(),
                        commands.position(),
                        group.count()));
                group.write(commands, reversed);
            }
        }
        ByteBuffer sectionBytes = builder.sectionBytes().duplicate().flip();
        byte[] sectionArray = new byte[sectionBytes.remaining()];
        sectionBytes.get(sectionArray);
        return new Frame(
                groups, ByteBuffer.wrap(commands.array()), ByteBuffer.wrap(sectionArray), builder.largestIndexCount());
    }

    /** The game's way, restated. */
    private static Frame game(List<Section> sections, boolean ordered) {
        record Key(
                Object vertexBuffer,
                @Nullable Object indexBuffer,
                @Nullable IndexType type) {}
        final class Group {
            final Key key;
            final List<int[]> draws = new ArrayList<>();

            Group(Key key) {
                this.key = key;
            }
        }
        List<List<Group>> layers = new ArrayList<>();
        for (int l = 0; l < LAYERS; l++) {
            layers.add(new ArrayList<>());
        }
        Map<Key, Group> byHeaps = new HashMap<>();
        List<int[]> entries = new ArrayList<>();
        List<Float> visibilities = new ArrayList<>();
        Key lastTranslucent = null;
        int largest = 0;
        for (Section section : sections) {
            for (LayerDraw draw : section.layers()) {
                Key key = new Key(draw.vertexBuffer(), draw.indexBuffer(), draw.indexType());
                int firstIndex = 0;
                if (draw.indexBuffer() == null) {
                    largest = Math.max(largest, draw.indexCount());
                } else {
                    firstIndex = (int) (draw.indexOffset() / draw.indexType().bytes);
                }
                long faceBytes = (draw.indexCount() / 6L) * FACE;
                int entry = entries.size();
                entries.add(new int[] {
                    section.x(),
                    section.y(),
                    section.z(),
                    (int) (draw.vertexOffset() / TEXEL),
                    (int) ((draw.vertexOffset() + faceBytes) / TEXEL)
                });
                visibilities.add(section.visibility());
                Group group = null;
                if (draw.layer() == TRANSLUCENT && ordered) {
                    if (key.equals(lastTranslucent)) {
                        group = layers.get(draw.layer()).getLast();
                    }
                    lastTranslucent = key;
                } else {
                    group = byHeaps.get(key);
                }
                if (group == null) {
                    group = new Group(key);
                    byHeaps.put(key, group);
                    layers.get(draw.layer()).add(group);
                }
                group.draws.add(new int[] {draw.indexCount(), 1, firstIndex, 0, entry});
            }
        }
        int total = 0;
        for (List<Group> groups : layers) {
            for (Group group : groups) {
                total += group.draws.size();
            }
        }
        ByteBuffer commands = ByteBuffer.allocate(total * 20).order(ByteOrder.nativeOrder());
        List<DrawnGroup> drawn = new ArrayList<>();
        for (int l = 0; l < LAYERS; l++) {
            boolean backToFront = l == TRANSLUCENT && ordered;
            List<Group> groups = backToFront ? layers.get(l).reversed() : layers.get(l);
            for (Group group : groups) {
                drawn.add(new DrawnGroup(
                        l,
                        group.key.vertexBuffer(),
                        group.key.indexBuffer(),
                        group.key.type(),
                        commands.position(),
                        group.draws.size()));
                for (int[] command : backToFront ? group.draws.reversed() : group.draws) {
                    for (int value : command) {
                        commands.putInt(value);
                    }
                }
            }
        }
        ByteBuffer sectionBytes = ByteBuffer.allocate(entries.size() * 24).order(ByteOrder.nativeOrder());
        for (int i = 0; i < entries.size(); i++) {
            int[] e = entries.get(i);
            sectionBytes.putInt(e[0]).putInt(e[1]).putInt(e[2]).putFloat(visibilities.get(i));
            sectionBytes.putInt(e[3]).putInt(e[4]);
        }
        return new Frame(drawn, ByteBuffer.wrap(commands.array()), ByteBuffer.wrap(sectionBytes.array()), largest);
    }
}
