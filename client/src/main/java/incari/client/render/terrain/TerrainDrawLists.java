package incari.client.render.terrain;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import incari.client.render.AnimatedSprites;
import incari.client.render.SectionLayers;
import incari.client.render.mesher.Layers;
import incari.mesher.Facings;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;

/**
 * The frame's terrain draw list, as the game's {@code LevelRenderer.prepareChunkRendersIndirect}
 * makes it (ADR 0030): the visible sections' layers grouped by the heap they're in, one indirect
 * command each, and a section entry per command (its origin, fade, and where its faces and quad
 * table start in the heap), in the same order with the same values ({@link DrawListBuilder}). What
 * differs is the cost. The game looks every section's allocations up in its heaps' hash maps and
 * makes objects for every draw, command and section entry every frame; here a section's draws are
 * kept until its mesh moves ({@link SectionDraws}), and the commands and section entries are
 * written straight into buffers kept from frame to frame.
 *
 * <p>Where Incari's mesher grouped a section's solid and cutout faces by facing, the runs facing
 * away from the camera are left out of its commands ({@link Facings#visible}): the GPU would have
 * culled each of those triangles after shading its vertices. Translucent faces keep their sorted
 * order and are drawn whole.
 *
 * <p>Render thread only, once a frame. Hot path: nothing is allocated per section.
 */
public final class TerrainDrawLists {

    private static final ChunkSectionLayer[] LAYERS = ChunkSectionLayer.values();
    private static final int COMMAND_BYTES = DrawListBuilder.COMMAND_BYTES;
    private static final int SECTION_BYTES = DrawListBuilder.SECTION_BYTES;

    /**
     * Whether the lists can be made for this game: they write 26.4's draws (faces pulled from a
     * texel buffer by vertex id, a section entry per command) since {@code DrawListBuilderTest}
     * checked them against the game's.
     */
    private static final boolean DRAWS_GAME_FORMAT = true;

    private static volatile boolean enabled = DRAWS_GAME_FORMAT;
    private static volatile boolean cullFacings = true;
    private static final TerrainDrawLists INSTANCE = new TerrainDrawLists();

    private final DrawListBuilder<GpuBuffer> list =
            new DrawListBuilder<>(LAYERS.length, Layers.index(ChunkSectionLayer.TRANSLUCENT));
    private long[] seenSprites = new long[4];
    private final int[] ranges = new int[2 * Facings.COUNT];

    private @Nullable GpuBuffer commandBuffer;
    private ByteBuffer commandBytes = ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder());
    private @Nullable GpuBuffer sectionBuffer;
    private final List<GpuBuffer> retired = new ArrayList<>();

    private TerrainDrawLists() {}

    /** The page's {@code ?drawlists=game}: the game's own draw list, to compare. */
    public static void setEnabled(boolean on) {
        enabled = on && DRAWS_GAME_FORMAT;
    }

    /** The page's {@code ?faces=all}: every quad drawn, whichever way it faces. */
    public static void setFacingCulling(boolean on) {
        cullFacings = on;
    }

    /** Hook ({@code LevelRenderer.prepareChunkRendersIndirect}): whether this makes the list. */
    public static boolean enabled() {
        return enabled;
    }

    /**
     * Hook: the frame's terrain draws, with indirect commands.
     *
     * @param visible the sections the occlusion graph reached, nearest first
     * @param fadeSeconds how long a new section takes to fade in (the game's option)
     * @param camera where the frame is drawn from
     */
    public static ChunkSectionsToRender prepare(
            @Nullable SectionRenderDispatcher dispatcher,
            List<SectionRenderDispatcher.RenderSection> visible,
            Matrix4fc modelView,
            boolean respectTranslucentOrder,
            double fadeSeconds,
            Vec3 camera) {
        return INSTANCE.build(dispatcher, visible, modelView, respectTranslucentOrder, fadeSeconds, camera);
    }

    private ChunkSectionsToRender build(
            @Nullable SectionRenderDispatcher dispatcher,
            List<SectionRenderDispatcher.RenderSection> visible,
            Matrix4fc modelView,
            boolean respectTranslucentOrder,
            double fadeSeconds,
            Vec3 camera) {
        for (GpuBuffer buffer : retired) {
            buffer.close();
        }
        retired.clear();
        java.util.Arrays.fill(seenSprites, 0L);
        list.begin();
        boolean spritesKnown = true;
        if (dispatcher != null) {
            dispatcher.lock();
            try {
                long fadeDuration = Util.toMillis(fadeSeconds);
                long now = Util.getMillis();
                int spriteGeneration = AnimatedSprites.generation();
                boolean culling = cullFacings;
                for (int s = 0; s < visible.size(); s++) {
                    SectionRenderDispatcher.RenderSection section = visible.get(s);
                    SectionMesh mesh = section.getSectionMesh();
                    if (!(mesh instanceof CompiledSectionMesh compiled)) {
                        continue;
                    }
                    SectionDraws draws = compiled.incariDraws;
                    draws.refresh(dispatcher, mesh);
                    BlockPos origin = section.getRenderOrigin();
                    boolean noted = false;
                    float visibility = 0.0F;
                    int facings = -1;
                    for (ChunkSectionLayer layer : SectionLayers.all()) {
                        int l = Layers.index(layer);
                        GpuBuffer vertexBuffer = draws.vertexBuffers[l];
                        if (!draws.present[l] || vertexBuffer == null) {
                            continue;
                        }
                        if (!noted) {
                            noted = true;
                            visibility = section.getVisibility(now, fadeDuration);
                            spritesKnown &= noteSprites(draws, spriteGeneration);
                        }
                        // The game makes an entry for each layer drawn, not each section.
                        int entry = list.section(
                                origin.getX(),
                                origin.getY(),
                                origin.getZ(),
                                visibility,
                                draws.faceStart[l],
                                draws.quadTableStart[l]);
                        GpuBuffer indexBuffer = draws.indexBuffers[l];
                        if (indexBuffer == null) {
                            list.sequential(draws.indexCount[l]);
                        }
                        DrawListBuilder.Group<GpuBuffer> group =
                                list.group(l, respectTranslucentOrder, vertexBuffer, indexBuffer, draws.indexTypes[l]);
                        int runs = runTotal(draws, l);
                        if (runs * 6 != draws.indexCount[l] || layer.translucent() || !culling) {
                            group.add(draws.indexCount[l], draws.firstIndex[l], entry);
                            continue;
                        }
                        if (facings == -1) {
                            facings = Facings.visible(
                                    (float) (camera.x - origin.getX()), (float) (camera.y - origin.getY()), (float)
                                            (camera.z - origin.getZ()));
                        }
                        addRuns(group, draws, l, facings, entry);
                    }
                }
            } finally {
                dispatcher.unlock();
            }
        }
        AnimatedSprites.terrainFrame(seenSprites, spritesKnown);
        return finish(modelView, respectTranslucentOrder);
    }

    /** All quads of a layer's runs by facing; 0 where the game's compiler meshed it. */
    private static int runTotal(SectionDraws draws, int layer) {
        int total = 0;
        for (int run = 0; run < Facings.COUNT; run++) {
            total += draws.run(layer, run);
        }
        return total;
    }

    /**
     * Adds a layer's runs whose facing the camera may see, runs next to each other as one command.
     * The indices are the game's sequential quads, so a range starting {@code q} faces into the
     * section is drawn from index {@code 6 q}: its vertex ids, and so the faces the shader pulls,
     * start {@code 4 q} past the section entry's first face.
     */
    private void addRuns(
            DrawListBuilder.Group<GpuBuffer> group, SectionDraws draws, int layer, int facings, int entry) {
        int[] runs = draws.facingRuns;
        if (runs == null) {
            return;
        }
        int count = Facings.visibleRanges(runs, layer * Facings.COUNT, facings, ranges);
        for (int i = 0; i < count; i++) {
            group.add(ranges[i * 2 + 1] * 6, draws.firstIndex[layer] + ranges[i * 2] * 6, entry);
        }
    }

    /** Adds the section's animated sprites to the frame's; false if it doesn't know them. */
    private boolean noteSprites(SectionDraws draws, int generation) {
        long[] sprites = draws.animatedSprites;
        if (sprites == null || draws.spriteGeneration != generation) {
            return false;
        }
        if (sprites.length > seenSprites.length) {
            seenSprites = java.util.Arrays.copyOf(seenSprites, sprites.length);
        }
        for (int i = 0; i < sprites.length; i++) {
            seenSprites[i] |= sprites[i];
        }
        return true;
    }

    /** Writes the commands and section entries to the GPU and hands the game its draw list. */
    @SuppressWarnings("deprecation") // the blocks atlas by the name the game itself still uses
    private ChunkSectionsToRender finish(Matrix4fc modelView, boolean respectTranslucentOrder) {
        int commands = list.commandCount();
        commandBytes.clear();
        if (commandBytes.capacity() < commands * COMMAND_BYTES) {
            commandBytes = ByteBuffer.allocateDirect(Integer.highestOneBit(Math.max(1, commands) * COMMAND_BYTES) * 2)
                    .order(ByteOrder.nativeOrder());
        }
        GpuBuffer commandTarget = commandBuffer(commandBytes.capacity());
        EnumMap<ChunkSectionLayer, List<ChunkSectionsToRender.GpuMultiDrawIndexedIndirect>> draws =
                new EnumMap<>(ChunkSectionLayer.class);
        for (ChunkSectionLayer layer : LAYERS) {
            int l = Layers.index(layer);
            int groups = list.groupCount(l);
            List<ChunkSectionsToRender.GpuMultiDrawIndexedIndirect> layerDraws = new ArrayList<>(groups);
            boolean reversed = list.reversed(l, respectTranslucentOrder);
            for (int i = 0; i < groups; i++) {
                // The game reverses the translucent groups and their draws: the visible sections
                // come nearest first, and translucent geometry is drawn farthest first.
                DrawListBuilder.Group<GpuBuffer> group = list.drawnGroup(l, i, respectTranslucentOrder);
                int offset = commandBytes.position();
                group.write(commandBytes, reversed);
                GpuBuffer indexBuffer = group.indexBuffer();
                layerDraws.add(new ChunkSectionsToRender.GpuMultiDrawIndexedIndirect(
                        group.vertexBuffer().slice(),
                        indexBuffer == null ? null : indexBuffer.slice(),
                        group.indexType(),
                        commandTarget.slice(offset, (long) group.count() * COMMAND_BYTES),
                        group.count()));
            }
            draws.put(layer, layerDraws);
        }
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        if (commandBytes.position() > 0) {
            encoder.writeToBuffer(commandTarget.slice(0, commandBytes.position()), commandBytes.flip());
        }
        ByteBuffer sectionBytes = list.sectionBytes();
        GpuBuffer sectionTarget = sectionBuffer(sectionBytes.capacity());
        GpuBufferSlice sectionSlice = sectionTarget.slice(0, sectionBytes.position());
        if (sectionBytes.position() > 0) {
            encoder.writeToBuffer(sectionSlice, sectionBytes.flip());
        }
        GpuTextureView atlas = Minecraft.getInstance()
                .getTextureManager()
                .getTexture(TextureAtlas.LOCATION_BLOCKS)
                .textureView();
        GpuBufferSlice terrainTransform = RenderSystem.getDynamicUniforms()
                .writeTerrainTransform(modelView, atlas.getWidth(0), atlas.getHeight(0));
        int largestIndexCount = list.largestIndexCount();
        RenderSystem.AutoStorageIndexBuffer autoIndices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        if (largestIndexCount != 0) {
            autoIndices.requestIndexCount(largestIndexCount);
        }
        return new ChunkSectionsToRender.DrawIndirect(terrainTransform, draws, largestIndexCount, sectionSlice);
    }

    private GpuBuffer commandBuffer(int bytes) {
        GpuBuffer buffer = commandBuffer;
        int size = Math.max(bytes, COMMAND_BYTES);
        if (buffer == null || buffer.size() < size) {
            if (buffer != null) {
                retired.add(buffer);
            }
            buffer = RenderSystem.getDevice()
                    .createBuffer(
                            () -> "Incari terrain commands",
                            GpuBuffer.USAGE_INDIRECT_PARAMETERS | GpuBuffer.USAGE_COPY_DST,
                            size);
            commandBuffer = buffer;
        }
        return buffer;
    }

    private GpuBuffer sectionBuffer(int bytes) {
        GpuBuffer buffer = sectionBuffer;
        int size = Math.max(bytes, SECTION_BYTES);
        if (buffer == null || buffer.size() < size) {
            if (buffer != null) {
                retired.add(buffer);
            }
            // An instance buffer, as the game's own section entries are (CHUNK_DATA_INSTANCED).
            buffer = RenderSystem.getDevice()
                    .createBuffer(
                            () -> "Incari terrain sections", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, size);
            sectionBuffer = buffer;
        }
        return buffer;
    }
}
