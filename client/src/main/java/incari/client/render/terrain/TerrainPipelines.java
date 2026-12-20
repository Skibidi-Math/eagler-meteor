package incari.client.render.terrain;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.pipeline.variant.TerrainRenderPipelineVariant;
import org.jspecify.annotations.Nullable;

/**
 * Terrain's pipelines by their parameters, from a small table. Since 26.4 the game makes them on
 * demand ({@code RenderPipelines.terrain}) and asks again for every layer every frame, and for each
 * OIT stage: each ask makes a parameters record, a key and a lambda and looks the key up in a
 * concurrent map. The game never forgets a pipeline it made, so neither does this table: the first
 * ask for a combination goes to the game, and every later one is an array read.
 *
 * <p>Any thread (the table's slots are read and written atomically). Hot path: nothing allocated
 * once a combination has been asked for.
 */
public final class TerrainPipelines {

    /** No OIT stage, then each of the game's three. */
    private static final int STAGE_SLOTS = 4;

    static final int LAYERS = 3;
    static final int SLOTS = LAYERS * 32 * STAGE_SLOTS;

    private static final AtomicReferenceArray<RenderPipeline> TABLE = new AtomicReferenceArray<>(SLOTS);

    private TerrainPipelines() {}

    /**
     * Hook ({@code ChunkSectionLayer.pipeline}): the game's terrain pipeline for these parameters,
     * the same object {@code RenderPipelines.terrain} gives.
     *
     * @param layer the section layer's ordinal, which picks its variant
     */
    public static RenderPipeline get(
            int layer,
            TerrainRenderPipelineVariant variant,
            boolean multiDraw,
            boolean improvedFog,
            boolean cloudsInFog,
            boolean wireframe,
            @Nullable OitStage oitStage,
            boolean hasWaterMask) {
        int slot = slot(layer, multiDraw, improvedFog, cloudsInFog, wireframe, oitStage, hasWaterMask);
        RenderPipeline pipeline = TABLE.get(slot);
        if (pipeline == null) {
            pipeline = RenderPipelines.terrain(new RenderPipelines.TerrainParameters(
                    variant, improvedFog, cloudsInFog, multiDraw, wireframe, oitStage, hasWaterMask));
            TABLE.set(slot, pipeline);
        }
        return pipeline;
    }

    /** Where a combination sits in the table: each a slot of its own. */
    static int slot(
            int layer,
            boolean multiDraw,
            boolean improvedFog,
            boolean cloudsInFog,
            boolean wireframe,
            @Nullable OitStage oitStage,
            boolean hasWaterMask) {
        if (layer < 0 || layer >= LAYERS) {
            throw new IllegalArgumentException("No section layer " + layer);
        }
        int flags = (multiDraw ? 1 : 0)
                | (improvedFog ? 2 : 0)
                | (cloudsInFog ? 4 : 0)
                | (wireframe ? 8 : 0)
                | (hasWaterMask ? 16 : 0);
        int stage = oitStage == null
                ? 0
                : switch (oitStage) {
                    case DEPTH_BOUNDS -> 1;
                    case TRANSMITTANCE -> 2;
                    case ACCUMULATE -> 3;
                };
        return (layer * 32 + flags) * STAGE_SLOTS + stage;
    }
}
