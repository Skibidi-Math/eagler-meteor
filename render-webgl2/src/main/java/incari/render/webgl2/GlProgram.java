package incari.render.webgl2;

import static org.teavm.jso.webgl.WebGL2RenderingContext.COMPILE_STATUS;
import static org.teavm.jso.webgl.WebGL2RenderingContext.FRAGMENT_SHADER;
import static org.teavm.jso.webgl.WebGL2RenderingContext.INVALID_INDEX;
import static org.teavm.jso.webgl.WebGL2RenderingContext.LINK_STATUS;
import static org.teavm.jso.webgl.WebGL2RenderingContext.VERTEX_SHADER;

import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.UniformType;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.teavm.jso.webgl.WebGL2RenderingContext;
import org.teavm.jso.webgl.WebGLProgram;
import org.teavm.jso.webgl.WebGLShader;
import org.teavm.jso.webgl.WebGLUniformLocation;

/**
 * A WebGL program, shared by every pipeline with the same {@link Key}: the game compiles a
 * pipeline once per subpass it's drawn in (the OIT stages, the GUI's passes), and those differ
 * only in which framebuffer they draw into, which WebGL doesn't build into a program.
 *
 * <p>Compiling doesn't wait. {@link #start} hands WebGL the sources and asks it to link; the
 * browser compiles on its GPU process (in parallel where it has KHR_parallel_shader_compile) while
 * the game goes on. Reading whether it worked is what waits, so that's left to {@link #finish}: at
 * the first draw, or earlier once the browser says it's done ({@link #completed}, with the
 * extension). Errors are still reported, then.
 */
final class GlProgram {

    /** What makes two pipelines' programs the same: the sources, and the uniforms' places, which become binding points. */
    record Key(
            String vertexGlsl,
            String fragmentGlsl,
            List<BindGroupLayout.UniformDescription> uniforms,
            boolean drawRows) {}

    private final WebGl2Device device;
    private final Key key;
    /** For messages: the stages' names. */
    private final String vertexName;

    private final String fragmentName;
    /**
     * Each uniform block's size as the linked program reports it, by uniform index (0 for
     * anything else). A driver may round a block up past the game's std140 size (Mesa's
     * radeonsi does, under ANGLE's OpenGL backend), and WebGL refuses to draw from a bound range
     * smaller than that.
     */
    private final int[] blockSizes;

    private @Nullable WebGLShader vertexShader;
    private @Nullable WebGLShader fragmentShader;
    private @Nullable WebGLProgram program;
    private boolean finished;
    private @Nullable String problem;
    private int users;

    GlProgram(WebGl2Device device, Key key, String vertexName, String fragmentName) {
        this.device = device;
        this.key = key;
        this.vertexName = vertexName;
        this.fragmentName = fragmentName;
        this.blockSizes = new int[key.uniforms().size()];
    }

    Key key() {
        return key;
    }

    /** Its stages, for messages about a program not yet drawn with. */
    String stages() {
        return vertexName + " and " + fragmentName;
    }

    /** Hands WebGL the sources and starts the link; no call here waits for the GPU. */
    void start() {
        WebGL2RenderingContext gl = device.gl();
        WebGLShader vertex = shader(VERTEX_SHADER, key.vertexGlsl());
        WebGLShader fragment = shader(FRAGMENT_SHADER, key.fragmentGlsl());
        WebGLProgram linked = gl.createProgram();
        gl.attachShader(linked, vertex);
        gl.attachShader(linked, fragment);
        gl.linkProgram(linked);
        vertexShader = vertex;
        fragmentShader = fragment;
        program = linked;
    }

    private WebGLShader shader(int type, String glsl) {
        WebGL2RenderingContext gl = device.gl();
        WebGLShader shader = gl.createShader(type);
        gl.shaderSource(shader, glsl);
        gl.compileShader(shader);
        return shader;
    }

    /** Whether {@link #finish} won't wait: finished, or done by the browser's own account (only with KHR_parallel_shader_compile). */
    boolean completed() {
        WebGLProgram linked = program;
        return finished
                || linked == null
                || (device.parallelShaderCompile() && WebGl.programCompleted(device.gl(), linked));
    }

    boolean finished() {
        return finished;
    }

    /**
     * Reads whether the link worked (waiting for it, if it hasn't yet) and binds the uniforms'
     * places; the program, or null if it can't draw, said once for {@code pipeline}.
     */
    @Nullable
    WebGLProgram finish(String pipeline) {
        if (finished) {
            return program;
        }
        finished = true;
        WebGLProgram linked = program;
        if (linked == null) {
            problem = "no program";
            return null;
        }
        WebGL2RenderingContext gl = device.gl();
        if (!gl.getProgramParameterb(linked, LINK_STATUS)) {
            problem = whyNotLinked(linked);
            WebGl.error("[Incari] " + pipeline + ": " + problem);
            deleteShaders();
            gl.deleteProgram(linked);
            program = null;
            return null;
        }
        // The program keeps what it needs; the shader objects only hold memory.
        deleteShaders();
        gl.useProgram(linked);
        device.state().forgetProgram();
        if (key.drawRows()) {
            int block = gl.getUniformBlockIndex(linked, DrawIdRewrite.BLOCK);
            if (block != INVALID_INDEX) {
                gl.uniformBlockBinding(linked, block, device.drawRows().binding());
            }
        }
        List<BindGroupLayout.UniformDescription> uniforms = key.uniforms();
        for (int i = 0; i < uniforms.size(); i++) {
            BindGroupLayout.UniformDescription uniform = uniforms.get(i);
            if (uniform.type() == UniformType.UNIFORM_BUFFER) {
                int block = gl.getUniformBlockIndex(linked, uniform.name());
                if (block != INVALID_INDEX) {
                    gl.uniformBlockBinding(linked, block, i);
                    blockSizes[i] = WebGl.uniformBlockDataSize(gl, linked, block);
                }
            } else if (uniform.type() == UniformType.COMBINED_IMAGE_SAMPLER
                    || uniform.type() == UniformType.TEXEL_BUFFER
                    || uniform.type() == UniformType.INPUT_ATTACHMENT) {
                // A texel buffer is a texture here (TexelBufferTexture), and so is an input
                // attachment (SPIRV-Cross's subpassLoad is a texelFetch): on its unit like a sampler.
                WebGLUniformLocation location = gl.getUniformLocation(linked, uniform.name());
                if (location != null) {
                    gl.uniform1i(location, i);
                }
            }
        }
        return linked;
    }

    /** A failed link's reason: a stage's compile log if one didn't compile, else the link's. */
    private String whyNotLinked(WebGLProgram linked) {
        WebGL2RenderingContext gl = device.gl();
        WebGLShader vertex = vertexShader;
        WebGLShader fragment = fragmentShader;
        if (vertex != null && !gl.getShaderParameterb(vertex, COMPILE_STATUS)) {
            return vertexName + " doesn't compile: " + gl.getShaderInfoLog(vertex);
        }
        if (fragment != null && !gl.getShaderParameterb(fragment, COMPILE_STATUS)) {
            return fragmentName + " doesn't compile: " + gl.getShaderInfoLog(fragment);
        }
        return "program doesn't link: " + gl.getProgramInfoLog(linked);
    }

    private void deleteShaders() {
        WebGL2RenderingContext gl = device.gl();
        if (vertexShader != null) {
            gl.deleteShader(vertexShader);
            vertexShader = null;
        }
        if (fragmentShader != null) {
            gl.deleteShader(fragmentShader);
            fragmentShader = null;
        }
    }

    /** Why it can't draw, once {@link #finish} said so; null while it can (or isn't finished). */
    @Nullable
    String problem() {
        return problem;
    }

    /** The size the program needs bound for uniform block {@code index}, or 0. Only once finished. */
    int blockSize(int index) {
        return blockSizes[index];
    }

    /** A pipeline uses it from now on. */
    void retain() {
        users++;
    }

    /** A pipeline is done with it; true when none is left and it was deleted. */
    boolean release() {
        if (--users > 0) {
            return false;
        }
        deleteShaders();
        WebGLProgram linked = program;
        if (linked != null) {
            device.state().forgetProgram();
            device.gl().deleteProgram(linked);
            program = null;
        }
        finished = true;
        problem = "closed";
        return true;
    }
}
