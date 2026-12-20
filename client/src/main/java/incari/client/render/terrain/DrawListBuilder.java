package incari.client.render.terrain;

import com.mojang.renderpearl.api.pipeline.IndexType;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import org.jspecify.annotations.Nullable;

/**
 * The frame's terrain draw list as plain data, without the GPU: the visible sections' layers
 * grouped by the heaps they're in, each a draw command, and each a section entry the terrain
 * shader reads by instance. The order and values are those of the game's
 * {@code LevelRenderer.extractSectionDrawGroups} and {@code prepareChunkRendersIndirect} for 26.4
 * ({@code DrawListBuilderTest} checks): layer by layer in the game's layer order, groups in the
 * order their first draw came, and the translucent layer's groups and draws reversed when its order
 * counts (farthest first).
 *
 * <p>Render thread only. Hot path: after the first frames grow the arrays, nothing is allocated.
 *
 * @param <B> the heaps' buffer type ({@code GpuBuffer} in the game; anything in tests)
 */
final class DrawListBuilder<B> {

    /** The game's {@code IndexedDraw}: index count, instance count, first index, base vertex, first instance. */
    static final int COMMAND_BYTES = 20;

    /**
     * The game's {@code ChunkSectionInfo} as its instanced storage packs it: an ivec3 origin, a float
     * visibility, an ivec2 of where the section's faces and its quad table start, in texels.
     */
    static final int SECTION_BYTES = 24;

    private final int layerCount;
    private final int translucentLayer;
    private final @Nullable Group<B>[][] groups;
    private final int[] groupCounts;
    private @Nullable Group<B> lastTranslucent;
    private ByteBuffer sectionBytes =
            ByteBuffer.allocateDirect(64 * SECTION_BYTES).order(ByteOrder.nativeOrder());
    private int sections;
    private int largestIndexCount;

    @SuppressWarnings({"unchecked", "rawtypes"}) // arrays of a generic type
    DrawListBuilder(int layerCount, int translucentLayer) {
        this.layerCount = layerCount;
        this.translucentLayer = translucentLayer;
        groups = new Group[layerCount][8];
        groupCounts = new int[layerCount];
    }

    /** Starts the frame's list, keeping the space the last one grew. */
    void begin() {
        Arrays.fill(groupCounts, 0);
        lastTranslucent = null;
        sectionBytes.clear();
        sections = 0;
        largestIndexCount = 0;
    }

    /** Adds a section's entry for one of its layers; returns its index, the draw's first instance. */
    int section(int x, int y, int z, float visibility, int faceStart, int quadTableStart) {
        if (sectionBytes.remaining() < SECTION_BYTES) {
            ByteBuffer grown =
                    ByteBuffer.allocateDirect(sectionBytes.capacity() * 2).order(ByteOrder.nativeOrder());
            grown.put(sectionBytes.flip());
            sectionBytes = grown;
        }
        sectionBytes
                .putInt(x)
                .putInt(y)
                .putInt(z)
                .putFloat(visibility)
                .putInt(faceStart)
                .putInt(quadTableStart);
        return sections++;
    }

    /** Notes a draw over the shared sequential indices, which must hold this many. */
    void sequential(int indexCount) {
        if (indexCount > largestIndexCount) {
            largestIndexCount = indexCount;
        }
    }

    /**
     * The group a layer's draw from these heaps goes in. Where the translucent layer's order counts,
     * only a run of consecutive draws from the same heaps share a group, so that order holds across
     * the layer; otherwise each layer has one group per set of heaps.
     */
    Group<B> group(int layer, boolean ordered, B vertexBuffer, @Nullable B indexBuffer, @Nullable IndexType indexType) {
        if (layer == translucentLayer && ordered) {
            Group<B> last = lastTranslucent;
            Group<B> group = last != null && last.holds(vertexBuffer, indexBuffer, indexType)
                    ? last
                    : newGroup(layer, vertexBuffer, indexBuffer, indexType);
            lastTranslucent = group;
            return group;
        }
        @Nullable Group<B>[] layerGroups = groups[layer];
        for (int i = 0; i < groupCounts[layer]; i++) {
            Group<B> group = layerGroups[i];
            if (group != null && group.holds(vertexBuffer, indexBuffer, indexType)) {
                return group;
            }
        }
        return newGroup(layer, vertexBuffer, indexBuffer, indexType);
    }

    private Group<B> newGroup(int layer, B vertexBuffer, @Nullable B indexBuffer, @Nullable IndexType indexType) {
        int index = groupCounts[layer]++;
        @Nullable Group<B>[] layerGroups = groups[layer];
        if (index == layerGroups.length) {
            layerGroups = Arrays.copyOf(layerGroups, index * 2);
            groups[layer] = layerGroups;
        }
        Group<B> group = layerGroups[index];
        if (group == null) {
            group = new Group<>();
            layerGroups[index] = group;
        }
        group.reset(vertexBuffer, indexBuffer, indexType);
        return group;
    }

    int layerCount() {
        return layerCount;
    }

    int groupCount(int layer) {
        return groupCounts[layer];
    }

    /** Whether the layer's groups and draws are drawn last first (the translucent layer, ordered). */
    boolean reversed(int layer, boolean ordered) {
        return layer == translucentLayer && ordered;
    }

    /** The layer's {@code i}th group in drawing order. */
    Group<B> drawnGroup(int layer, int i, boolean ordered) {
        int at = reversed(layer, ordered) ? groupCounts[layer] - 1 - i : i;
        Group<B> group = groups[layer][at];
        if (group == null) {
            throw new IllegalStateException("No draw group " + at + " in layer " + layer);
        }
        return group;
    }

    /** All the frame's commands. */
    int commandCount() {
        int commands = 0;
        for (int l = 0; l < layerCount; l++) {
            for (int g = 0; g < groupCounts[l]; g++) {
                Group<B> group = groups[l][g];
                commands += group == null ? 0 : group.count;
            }
        }
        return commands;
    }

    int largestIndexCount() {
        return largestIndexCount;
    }

    int sectionCount() {
        return sections;
    }

    /** The section entries so far, from 0 to the position. */
    ByteBuffer sectionBytes() {
        return sectionBytes;
    }

    /** The draws from one vertex heap (and index heap) of a layer. */
    static final class Group<B> {

        private @Nullable B vertexBuffer;
        private @Nullable B indexBuffer;
        private @Nullable IndexType indexType;
        /** Index count, first index and first instance (the section entry) of each command. */
        private int[] commands = new int[3 * 64];

        private int count;

        void reset(B vertices, @Nullable B indices, @Nullable IndexType type) {
            vertexBuffer = vertices;
            indexBuffer = indices;
            indexType = type;
            count = 0;
        }

        @SuppressWarnings("ReferenceEquality") // the same heaps, not equal ones
        boolean holds(B vertices, @Nullable B indices, @Nullable IndexType type) {
            return vertices == vertexBuffer && indices == indexBuffer && type == indexType;
        }

        B vertexBuffer() {
            B buffer = vertexBuffer;
            if (buffer == null) {
                throw new IllegalStateException("A draw group without its vertex heap");
            }
            return buffer;
        }

        @Nullable
        B indexBuffer() {
            return indexBuffer;
        }

        @Nullable
        IndexType indexType() {
            return indexType;
        }

        int count() {
            return count;
        }

        void add(int indexCount, int firstIndex, int section) {
            if ((count + 1) * 3 > commands.length) {
                commands = Arrays.copyOf(commands, commands.length * 2);
            }
            int at = count++ * 3;
            commands[at] = indexCount;
            commands[at + 1] = firstIndex;
            commands[at + 2] = section;
        }

        /** Writes the commands as the game's {@code IndexedDraw}s, last first if {@code reversed}. */
        void write(ByteBuffer out, boolean reversed) {
            for (int i = 0; i < count; i++) {
                int at = (reversed ? count - 1 - i : i) * 3;
                // Faces are pulled by vertex id from the section entry's start: no base vertex.
                out.putInt(commands[at])
                        .putInt(1)
                        .putInt(commands[at + 1])
                        .putInt(0)
                        .putInt(commands[at + 2]);
            }
        }
    }
}
