package incari.client.render;

import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import org.jspecify.annotations.Nullable;

/**
 * The compiled pipelines {@code PipelineCache} last handed out, by pipeline and subpass, compared
 * by identity. Every draw asks for its pipeline ({@code RenderSystem.getCompiledPipeline}), and the
 * cache answers by making a key record and hashing it into a map each time; a frame asks for the
 * same few dozen pipelines over and over. A slot per pipeline and subpass hash, overwritten on a
 * collision: a miss only costs the cache's own lookup.
 */
public final class CompiledPipelines {

    private static final int SLOTS = 256;

    private record Slot(
            PipelineCache cache,
            RenderPipeline pipeline,
            RenderPassLayout.Subpass subpass,
            CompiledRenderPipeline compiled) {}

    /** Render thread only, as the game draws. */
    private static final @Nullable Slot[] SLOTS_BY_HASH = new Slot[SLOTS];

    private CompiledPipelines() {}

    /** Hook ({@code PipelineCache.get(pipeline, subpass)}): what {@code cache} has, or compiles, for them. */
    public static @Nullable CompiledRenderPipeline get(
            PipelineCache cache, RenderPipeline pipeline, RenderPassLayout.Subpass subpass) {
        if (!RenderSystem.isOnRenderThread()) {
            return cache.get(new PipelineCache.Key(pipeline, subpass));
        }
        int index = (System.identityHashCode(pipeline) * 31 + System.identityHashCode(subpass)) & (SLOTS - 1);
        Slot slot = SLOTS_BY_HASH[index];
        if (slot != null && slot.cache() == cache && slot.pipeline() == pipeline && slot.subpass() == subpass) {
            return slot.compiled();
        }
        CompiledRenderPipeline compiled = cache.get(new PipelineCache.Key(pipeline, subpass));
        if (compiled != null) {
            SLOTS_BY_HASH[index] = new Slot(cache, pipeline, subpass, compiled);
        }
        return compiled;
    }

    /** Hook ({@code PipelineCache.clear}): {@code cache} closed its pipelines. */
    public static void forget(PipelineCache cache) {
        for (int i = 0; i < SLOTS; i++) {
            Slot slot = SLOTS_BY_HASH[i];
            if (slot != null && slot.cache() == cache) {
                SLOTS_BY_HASH[i] = null;
            }
        }
    }
}
