package incari.render.webgl2;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PolygonMode;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.teavm.jso.webgl.WebGLProgram;

/**
 * A pipeline: its translated program plus the fixed-function state the game describes with it.
 *
 * <p>The program ({@link GlProgram}) starts compiling when the game compiles the pipeline, which
 * it does for every pipeline it has before the title screen, but nothing waits for it until the
 * first draw: on a Chromebook each wait for a link costs milliseconds of the page's only thread.
 * Pipelines that differ only in their subpass share one. A pipeline WebGL2 can't run, or whose
 * program fails to link, draws nothing and says why once.
 *
 * <p>Uniform {@code i} of the pipeline (the frontend's index) is uniform block binding point
 * {@code i} or texture unit {@code i}, fixed when the program links.
 *
 * <p>A pipeline with {@link #drawRows() draw rows} reads its per-instance inputs from a uniform
 * block by {@code gl_DrawID} instead of from attributes ({@link DrawIdRewrite}): the game's
 * multi-draw terrain pipelines, where the device has {@code WEBGL_multi_draw}.
 */
final class WebGl2Pipeline implements BackendRenderPipeline {

    private final WebGl2Device device;
    private final @Nullable PipelineCompiler compiler;
    private final String name;
    private final @Nullable GlProgram program;
    private final List<BindGroupLayout.UniformDescription> uniforms;
    private final List<VertexLayout.Binding> attributes;
    private final VertexLayout.@Nullable DrawRowLayout drawRows;
    private final boolean terrain;
    private final int drawMode;
    private final boolean cull;
    private final boolean wireframe;
    private final @Nullable DepthStencilState depthState;
    private final @Nullable BlendFunction blend;
    private final int colorMask;
    private final @Nullable String unsupported;
    private boolean reported;
    private boolean closed;

    private WebGl2Pipeline(
            WebGl2Device device,
            @Nullable PipelineCompiler compiler,
            RenderPipeline pipeline,
            @Nullable GlProgram program,
            List<VertexLayout.Binding> attributes,
            VertexLayout.@Nullable DrawRowLayout drawRows,
            @Nullable String unsupported) {
        this.device = device;
        this.compiler = compiler;
        this.name = pipeline.getLocation().toString();
        this.program = program;
        this.uniforms = BindGroupLayout.flattenUniforms(pipeline.getBindGroupLayouts());
        this.drawRows = drawRows;
        this.attributes = drawRows != null ? drawRows.attributes() : List.copyOf(attributes);
        // The profiler counts terrain's draws apart from the rest.
        this.terrain = pipeline.getLocation().getPath().contains("terrain");
        this.drawMode = GlFormats.drawMode(pipeline.getPrimitiveTopology());
        this.cull = pipeline.isCull();
        this.wireframe = pipeline.getPolygonMode() == PolygonMode.WIREFRAME;
        this.depthState = pipeline.getDepthStencilState();
        // WebGL2 has one blend state and one color mask for all attachments (per-attachment ones need
        // OES_draw_buffers_indexed); the game's blend is the same on every target by construction.
        BlendFunction firstBlend = null;
        int mask = ColorTargetState.WRITE_ALL;
        for (ColorTargetState target : pipeline.getColorTargetStates()) {
            if (target != null) {
                if (firstBlend == null && target.blendFunction().isPresent()) {
                    firstBlend = target.blendFunction().get();
                }
                mask = target.writeMask();
                break;
            }
        }
        this.blend = firstBlend;
        this.colorMask = mask;
        this.unsupported = unsupported;
    }

    /** A pipeline drawn with {@code program} (shared, {@link PipelineCompiler#program}). */
    static WebGl2Pipeline of(
            WebGl2Device device,
            PipelineCompiler compiler,
            RenderPipeline pipeline,
            GlProgram program,
            List<VertexLayout.Binding> attributes) {
        return new WebGl2Pipeline(device, compiler, pipeline, program, attributes, null, null);
    }

    /** A pipeline whose per-instance inputs are read as draw rows ({@link DrawIdRewrite}), its program's vertex shader rewritten for them. */
    static WebGl2Pipeline withDrawRows(
            WebGl2Device device,
            PipelineCompiler compiler,
            RenderPipeline pipeline,
            GlProgram program,
            VertexLayout.DrawRowLayout drawRows) {
        return new WebGl2Pipeline(device, compiler, pipeline, program, drawRows.attributes(), drawRows, null);
    }

    /** A pipeline that draws nothing, because {@code reason}. */
    static WebGl2Pipeline unsupported(WebGl2Device device, RenderPipeline pipeline, String reason) {
        return new WebGl2Pipeline(device, null, pipeline, null, List.of(), null, reason);
    }

    String name() {
        return name;
    }

    List<VertexLayout.Binding> attributes() {
        return attributes;
    }

    /** Where the per-instance inputs come from if they're read as draw rows; null if they aren't. */
    VertexLayout.@Nullable DrawRowLayout drawRows() {
        return drawRows;
    }

    /** Whether it can't draw: unsupported, or its program didn't compile or link (as far as is known yet). */
    boolean failed() {
        return problem() != null;
    }

    private @Nullable String problem() {
        if (unsupported != null) {
            return unsupported;
        }
        GlProgram shared = program;
        return shared == null ? "no shaders" : shared.problem();
    }

    /** Whether this draws terrain. */
    boolean terrain() {
        return terrain;
    }

    /** The size the program needs bound for uniform block {@code index}, or 0. */
    int blockSize(int index) {
        GlProgram shared = program;
        return shared == null ? 0 : shared.blockSize(index);
    }

    List<BindGroupLayout.UniformDescription> uniforms() {
        return uniforms;
    }

    int drawMode() {
        return drawMode;
    }

    /**
     * Makes this the current program with its state, finishing its link first if nothing has
     * yet; false if it can't draw (the draw is then skipped).
     */
    boolean use() {
        if (closed) {
            return false;
        }
        WebGLProgram linked = finish();
        GlProgram shared = program;
        if (linked == null || shared == null) {
            if (!reported) {
                reported = true;
                WebGl.warn("[Incari] Skipping draws of " + name + ": " + problem());
            }
            return false;
        }
        GlState state = device.state();
        state.program(shared, linked);
        state.cull(cull);
        state.polygonLines(wireframe);
        state.depth(depthState);
        state.blend(blend);
        state.colorMask(colorMask);
        return true;
    }

    /** Finishes the program's link (waiting for it if it isn't done); null if the pipeline can't be drawn. */
    @Nullable
    WebGLProgram finish() {
        GlProgram shared = program;
        return shared == null || unsupported != null ? null : shared.finish(name);
    }

    @Override
    public boolean isClosed() {
        return closed;
    }

    @Override
    public void close() {
        if (!closed) {
            closed = true;
            GlProgram shared = program;
            if (shared != null && compiler != null) {
                compiler.release(shared);
            }
        }
    }
}
