package incari.render.webgl2;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.ShaderSource;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.PolygonMode;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.frontend.FrontendRenderPipeline;
import incari.render.webgl2.shaders.ShaderManifest;
import incari.render.webgl2.shaders.ShaderStageKey;
import incari.render.webgl2.shaders.SourceHash;
import incari.render.webgl2.shaders.TranslatedStage;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntLists;
import it.unimi.dsi.fastutil.objects.Object2IntArrayMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntMaps;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * Turns the game's pipeline descriptions into WebGL2 pipelines, from the shaders the build
 * translated ({@link ShaderManifest}) rather than by compiling GLSL at run time as the game's
 * other backends do. The frontend's render passes only take its own pipeline type, so the result
 * is wrapped in one, with the uniform indices it binds by.
 *
 * <p>A pipeline WebGL2 can't run yet still compiles: to a pipeline that skips its draws. The game
 * refuses to load at all if a required pipeline fails, and the title screen doesn't need clouds.
 *
 * <p>Programs ({@link GlProgram}) start compiling here, when the game compiles its pipelines, and
 * are shared by every pipeline with the same sources and uniforms. Nothing waits for a link until
 * a draw needs it, except under {@code ?shaders=eager} and for Incari's instanced copies, which
 * must know now whether they link. With KHR_parallel_shader_compile, {@link #finishCompleted}
 * finishes the ones the browser is done with between frames, so the first draw doesn't wait.
 */
final class PipelineCompiler {

    /** The define of the game's terrain pipelines for indirect multi-draws. */
    private static final String MULTIDRAW_TERRAIN = "MULTIDRAW_TERRAIN";

    private final WebGl2Device device;
    private final ShaderManifest manifest;
    private final boolean eager;
    private final Set<String> warnedSources = new HashSet<>();
    private final Map<GlProgram.Key, GlProgram> programs = new HashMap<>();
    /** Programs started but not finished, oldest first. */
    private final ArrayDeque<GlProgram> unfinished = new ArrayDeque<>();

    PipelineCompiler(WebGl2Device device, ShaderManifest manifest, boolean eager) {
        this.device = device;
        this.manifest = manifest;
        this.eager = eager;
    }

    CompiledRenderPipeline.Pending compile(
            RenderPipeline pipeline, RenderPassLayout.Subpass subpass, ShaderSource source) {
        WebGl2Pipeline backend = backendPipeline(pipeline, source);
        if (eager || instanced(pipeline)) {
            backend.finish();
        }
        if (instanced(pipeline) && backend.failed()) {
            // Incari's own copy: no pipeline at all, so the game's model renderer sees it
            // can't draw instanced and draws those models its own way, instead of skipping them.
            backend.close();
            return CompiledRenderPipeline.Pending.NULL;
        }
        // The game binds uniforms by the index it finds by name; here that's each uniform's place
        // in the pipeline's bind groups, which is also its binding point or texture unit
        // (WebGl2Pipeline). The game works these out from SPIR-V reflection, which the browser
        // hasn't got, so every declared uniform is listed, used by the shaders or not.
        List<BindGroupLayout.UniformDescription> declared =
                BindGroupLayout.flattenUniforms(pipeline.getBindGroupLayouts());
        Object2IntMap<String> indices = new Object2IntArrayMap<>(declared.size());
        List<CompiledRenderPipeline.CreateInfo.Uniform> uniforms = new ArrayList<>(declared.size());
        TranslatedStage fragment = stage(pipeline, ShaderType.FRAGMENT, source);
        for (int i = 0; i < declared.size(); i++) {
            BindGroupLayout.UniformDescription uniform = declared.get(i);
            indices.put(uniform.name(), i);
            // Only fragment shaders read input attachments; the build noted each one's index.
            int inputAttachment = uniform.type() == UniformType.INPUT_ATTACHMENT && fragment != null
                    ? fragment.inputAttachmentIndex(uniform.name())
                    : -1;
            uniforms.add(new CompiledRenderPipeline.CreateInfo.Uniform(
                    uniform.name(), inputAttachment, i, uniform.type(), uniform.gpuFormat()));
        }
        IntList slots = new IntArrayList();
        List<@Nullable VertexFormat> formats = pipeline.getVertexFormatBindings();
        for (int i = 0; i < formats.size(); i++) {
            if (formats.get(i) != null) {
                slots.add(i);
            }
        }
        CompiledRenderPipeline compiled = new FrontendRenderPipeline(
                pipeline.getLocation().toString(),
                backend,
                IntLists.unmodifiable(slots),
                Object2IntMaps.unmodifiable(indices),
                List.copyOf(uniforms),
                pipeline.getColorTargetStates(),
                pipeline.getDepthStencilState() != null,
                pipeline.pushConstantSize(),
                subpass);
        return () -> compiled;
    }

    private WebGl2Pipeline backendPipeline(RenderPipeline pipeline, ShaderSource source) {
        if (pipeline.getPolygonMode() == PolygonMode.WIREFRAME && !device.hasPolygonMode()) {
            return WebGl2Pipeline.unsupported(
                    device, pipeline, "wireframe (this browser has no WEBGL_polygon_mode, a debug view)");
        }
        TranslatedStage vertex = stage(pipeline, ShaderType.VERTEX, source);
        TranslatedStage fragment = stage(pipeline, ShaderType.FRAGMENT, source);
        if (vertex == null || fragment == null) {
            return WebGl2Pipeline.unsupported(
                    device,
                    pipeline,
                    "its shaders aren't in shaders.json (the build translates only the vanilla pipelines)");
        }
        String unsupported = vertex.unsupported() != null ? vertex.unsupported() : fragment.unsupported();
        if (unsupported != null) {
            return WebGl2Pipeline.unsupported(device, pipeline, unsupported);
        }
        if (instancedParticles(pipeline)) {
            // An instanced copy of a particle pipeline (ADR 0032): each particle's quad worked out per instance.
            try {
                vertex = ParticleInstanceRewrite.rewrite(vertex);
            } catch (IllegalArgumentException e) {
                WebGl.error("[Incari] " + pipeline.getLocation() + " can't draw instanced: " + e.getMessage());
                return WebGl2Pipeline.unsupported(device, pipeline, "instanced particles: " + e.getMessage());
            }
        } else if (instanced(pipeline)) {
            // An instanced copy of an entity pipeline: the model's parts placed per instance.
            try {
                vertex = EntityInstanceRewrite.rewrite(vertex);
            } catch (IllegalArgumentException e) {
                WebGl.error("[Incari] " + pipeline.getLocation() + " can't draw instanced: " + e.getMessage());
                return WebGl2Pipeline.unsupported(device, pipeline, "instanced models: " + e.getMessage());
            }
        }
        try {
            List<VertexLayout.Binding> layout =
                    VertexLayout.of(pipeline.getVertexFormatBindings(), vertex.attributes());
            // The game's multi-draw terrain pipelines, the only ones with per-instance data: their
            // draws are indirect, and each section's instance data is read by gl_DrawID.
            VertexLayout.DrawRowLayout rows =
                    device.multiDraw() && pipeline.getShaderDefines().flags().contains(MULTIDRAW_TERRAIN)
                            ? VertexLayout.drawRows(layout, vertex.attributes())
                            : null;
            if (rows != null) {
                String rewritten = null;
                try {
                    rewritten = DrawIdRewrite.rewrite(vertex.glsl(), rows.inputs());
                } catch (IllegalArgumentException e) {
                    WebGl.warn("[Incari] " + pipeline.getLocation() + " draws without multi-draw: " + e.getMessage());
                }
                if (rewritten != null) {
                    return WebGl2Pipeline.withDrawRows(
                            device, this, pipeline, program(pipeline, vertex, rewritten, fragment, true), rows);
                }
            }
            return WebGl2Pipeline.of(
                    device, this, pipeline, program(pipeline, vertex, vertex.glsl(), fragment, false), layout);
        } catch (VertexLayout.MismatchException e) {
            return WebGl2Pipeline.unsupported(
                    device, pipeline, e.getMessage() == null ? "vertex layout" : e.getMessage());
        }
    }

    /**
     * The program for these sources and the pipeline's uniforms: the one already started for
     * another pipeline (another subpass of this one, mostly), or a new one, started now.
     */
    private GlProgram program(
            RenderPipeline pipeline,
            TranslatedStage vertex,
            String vertexGlsl,
            TranslatedStage fragment,
            boolean drawRows) {
        GlProgram.Key key = new GlProgram.Key(
                vertexGlsl,
                fragment.glsl(),
                List.copyOf(BindGroupLayout.flattenUniforms(pipeline.getBindGroupLayouts())),
                drawRows);
        GlProgram program = programs.get(key);
        if (program == null) {
            program = new GlProgram(device, key, vertex.key(), fragment.key());
            program.start();
            programs.put(key, program);
            unfinished.add(program);
        }
        program.retain();
        return program;
    }

    /** A pipeline closed; its program goes once no pipeline uses it. */
    void release(GlProgram program) {
        if (program.release()) {
            programs.remove(program.key());
            unfinished.remove(program);
        }
    }

    /**
     * Finishes up to {@code most} programs the browser has finished linking, without waiting for
     * any; called between frames. Only with KHR_parallel_shader_compile: without it, asking whether
     * a link is done waits for it.
     */
    void finishCompleted(int most) {
        if (!device.parallelShaderCompile()) {
            return;
        }
        int done = 0;
        while (done < most && !unfinished.isEmpty()) {
            GlProgram next = unfinished.peekFirst();
            if (next.finished()) {
                unfinished.pollFirst();
                continue;
            }
            if (!next.completed()) {
                // Links finish roughly in the order they started; the rest can wait for a later frame.
                return;
            }
            unfinished.pollFirst();
            next.finish(next.stages());
            done++;
        }
    }

    /** Whether the pipeline is one of Incari's instanced copies (an entity's or a particle's). */
    private static boolean instanced(RenderPipeline pipeline) {
        Set<String> flags = pipeline.getShaderDefines().flags();
        return flags.contains(EntityInstanceRewrite.FLAG) || flags.contains(ParticleInstanceRewrite.FLAG);
    }

    private static boolean instancedParticles(RenderPipeline pipeline) {
        return pipeline.getShaderDefines().flags().contains(ParticleInstanceRewrite.FLAG);
    }

    /**
     * The defines the build translated the pipeline's shaders with: its own, less the flag of an
     * instanced copy, which is the copied pipeline's shaders rewritten here.
     */
    private static ShaderDefines translatedDefines(RenderPipeline pipeline) {
        ShaderDefines defines = pipeline.getShaderDefines();
        if (!instanced(pipeline)) {
            return defines;
        }
        Set<String> flags = new HashSet<>(defines.flags());
        flags.remove(EntityInstanceRewrite.FLAG);
        flags.remove(ParticleInstanceRewrite.FLAG);
        return new ShaderDefines(defines.values(), flags);
    }

    private @Nullable TranslatedStage stage(RenderPipeline pipeline, ShaderType type, ShaderSource source) {
        Identifier id = pipeline.getShaders().get(type);
        if (id == null) {
            return null;
        }
        ShaderStageKey key = ShaderStageKey.of(type, id, translatedDefines(pipeline));
        TranslatedStage stage = null;
        if (device.depthZeroToOne()) {
            // The game compiles its shaders for a 0-to-1 depth range when the device has one; the
            // build translated a second variant of the stages that define changes.
            stage = manifest.stage(key.withFlag(ShaderStageKey.DEPTH_IS_ZERO_TO_ONE));
        }
        if (stage == null) {
            stage = manifest.stage(key);
        }
        if (stage != null) {
            String text = source.getShader(id, type);
            if (text != null && !SourceHash.of(text).equals(stage.sourceHash()) && warnedSources.add(id + " " + type)) {
                // Translating shaders in the page needs a GLSL compiler there; until then packs
                // can't change shaders, and the vanilla translation keeps the game drawing.
                WebGl.warn("[Incari] A resource pack changed " + type.getName() + " shader " + id
                        + "; the browser build still uses the vanilla one");
            }
        }
        return stage;
    }
}
