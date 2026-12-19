package incari.client.render;

import com.mojang.renderpearl.backend.api.RenderPassBackend;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import java.util.Map;
import java.util.function.BiConsumer;
import org.jspecify.annotations.Nullable;

/**
 * A render pass's uniforms handed to a newly set pipeline. The game hands them over by setting
 * each one again, which also puts it back in the pass's map, where it already is: a hash, a key
 * comparison and a store for every uniform at every pipeline change, only to change nothing. A
 * crowded lobby changes pipeline a few hundred times a frame. Here each is only given to the
 * backend at the pipeline's index for it, as the game's own call ends up doing.
 *
 * <p>Render thread only. Hot path, doesn't allocate.
 */
public final class PassUniforms {

    private static final Rebind REBIND = new Rebind();

    private PassUniforms() {}

    /**
     * Hook ({@code FrontendRenderPass.setPipeline}): gives {@code backend} each uniform in
     * {@code uniforms} that the pipeline has an index for.
     */
    public static void rebind(Map<String, Object> uniforms, Object2IntMap<String> indices, RenderPassBackend backend) {
        if (uniforms.isEmpty()) {
            return;
        }
        Rebind rebind = REBIND;
        rebind.indices = indices;
        rebind.backend = backend;
        try {
            uniforms.forEach(rebind);
        } finally {
            rebind.indices = null;
            rebind.backend = null;
        }
    }

    /** One reused visitor, so a pipeline change makes no lambda. */
    private static final class Rebind implements BiConsumer<String, Object> {
        @Nullable
        Object2IntMap<String> indices;

        @Nullable
        RenderPassBackend backend;

        @Override
        public void accept(String name, Object value) {
            Object2IntMap<String> pipelineIndices = indices;
            RenderPassBackend target = backend;
            if (pipelineIndices == null || target == null) {
                return;
            }
            int index = pipelineIndices.getOrDefault(name, -1);
            if (index != -1) {
                target.setUniform(index, value);
            }
        }
    }
}
