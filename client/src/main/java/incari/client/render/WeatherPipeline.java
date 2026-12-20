package incari.client.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.pipeline.variant.ParticleRenderPipelineVariant;
import org.jspecify.annotations.Nullable;

/**
 * Weather's pipeline for each OIT stage, found once. The game asks {@code RenderPipelines} for it
 * every frame, and every stage under improved transparency, which makes a parameters record, a key
 * and a lambda and looks the key up each time; the answer never changes, as the game never forgets
 * a pipeline it made from parameters.
 */
public final class WeatherPipeline {

    /** By stage: none first, then each {@link OitStage} by ordinal. Render thread only. */
    private static final @Nullable RenderPipeline[] BY_STAGE = new RenderPipeline[OitStage.values().length + 1];

    private WeatherPipeline() {}

    /** Hook ({@code WeatherEffectRenderer.render}): the pipeline the game would make for {@code stage}. */
    public static RenderPipeline of(@Nullable OitStage stage) {
        int index = stage == null ? 0 : stage.ordinal() + 1;
        RenderPipeline pipeline = BY_STAGE[index];
        if (pipeline == null) {
            pipeline = RenderPipelines.particle(
                    new RenderPipelines.ParticleParameters(ParticleRenderPipelineVariant.WEATHER, stage));
            BY_STAGE[index] = pipeline;
        }
        return pipeline;
    }
}
