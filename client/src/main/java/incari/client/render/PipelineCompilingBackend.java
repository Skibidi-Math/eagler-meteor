package incari.client.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.ShaderSource;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import org.jspecify.annotations.Nullable;

/**
 * A graphics backend that compiles pipelines itself. The game's {@code PipelineBuilder} normally
 * compiles every pipeline's GLSL to SPIR-V through shaderc, a native library, and hands the device
 * the SPIR-V; the browser has no shaderc, so its WebGL2 backend brings shaders the build already
 * translated. A backend installed here gets the builder's pipeline requests directly, and the
 * builder never creates its shaderc compiler.
 */
public interface PipelineCompilingBackend {

    /**
     * Compiles {@code pipeline} for {@code subpass}, as {@code PipelineBuilder.compilePipeline}
     * does. The result must be a pipeline the frontend's render passes accept
     * ({@code FrontendRenderPipeline}); a pipeline that can't be compiled is
     * {@link CompiledRenderPipeline.Pending#NULL}.
     */
    CompiledRenderPipeline.Pending compilePipeline(
            RenderPipeline pipeline, RenderPassLayout.Subpass subpass, ShaderSource shaderSource);

    /** Makes {@code backend} compile every pipeline from now on. Call before the game builds its first. */
    static void install(PipelineCompilingBackend backend) {
        Holder.installed = backend;
    }

    /** Hook ({@code PipelineBuilder}): the backend that compiles pipelines, or null for the game's way. */
    static @Nullable PipelineCompilingBackend installed() {
        return Holder.installed;
    }

    /** Where {@link #install} keeps the backend; an interface can't hold a mutable field. */
    final class Holder {
        private static volatile @Nullable PipelineCompilingBackend installed;

        private Holder() {}
    }
}
