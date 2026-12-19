package incari.client.render.entity;

import static org.assertj.core.api.Assertions.assertThat;

import incari.client.testing.TestPlatform;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.pipeline.variant.EntityRenderPipelineVariant;
import org.junit.jupiter.api.Test;

/** Which of the game's pipelines get an instanced copy. */
class InstancedPipelinesTest {

    @Test
    void opaqueEntityPipelinesAreCopied() {
        TestPlatform.install();
        assertThat(InstancedPipelines.of(RenderPipelines.entity(
                        new RenderPipelines.EntityParameters(EntityRenderPipelineVariant.ARMOR_CUTOUT_NO_CULL, null))))
                .isNotNull();
        assertThat(InstancedPipelines.of(RenderPipelines.entity(
                        new RenderPipelines.EntityParameters(EntityRenderPipelineVariant.CUTOUT, null))))
                .isNotNull();
    }
}
