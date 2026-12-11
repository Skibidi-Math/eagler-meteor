package incari.client.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.font.PlainTextRenderable;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;

/**
 * A kept text's vertices, written again each frame instead of being built again (ADR 0084). Each
 * frame the game walks every glyph of every sign line, name tag and text display in view: picks its
 * render type and vertex builder, works out its shadow, bold and italic corners, and writes them. A
 * kept layout ({@link TextLayouts}) draws the same quads every time, only placed by a new pose and
 * lit by a new light. So its vertices are written once into arrays, in the text's own space, for
 * each way it's drawn (normal, see-through, polygon offset), and replayed: each one placed by the
 * pose exactly as the game places it (JOML's fused multiply-adds, in its order), with the light it's
 * drawn with. The bytes are the game's, in the same draws, in the same order.
 *
 * <p>Only text whose every part is a font sheet's glyph or effect (a background, an underline) is
 * replayed: their render types and vertices are fixed for the layout. A player's head or an atlas
 * sprite in text ({@link PlainTextRenderable}) can change its texture as a skin loads, so such text
 * is drawn the game's way, as is text with a render type the game doesn't merge into one draw.
 *
 * <p>Render thread only: one recorder, nothing allocated once a text's way of drawing is recorded.
 */
public final class TextReplay implements Font.PreparedText {

    /** The light a text is recorded with; replayed as the light it's drawn with. No real light is this. */
    static final int LIGHT_MARK = 0x7EAD7EAD;

    /** The pose a text is recorded with: the recorder takes positions as they are, in the text's space. */
    private static final Matrix4fc RECORDING_POSE = new Matrix4f();

    private static final Font.DisplayMode[] MODES = Font.DisplayMode.values();

    private static volatile boolean enabled = true;

    private static final Recorder RECORDER = new Recorder();

    private final Font.PreparedText text;
    private final TextRenderable[] parts;
    /** Each way of drawing's recording, by the mode's ordinal; made when first drawn that way. */
    private final @Nullable Recording[] recordings = new Recording[MODES.length];

    private final Head head = new Head();
    /** The recording the head picked for the visit under way. */
    private @Nullable Recording current;

    private TextReplay(Font.PreparedText text, TextRenderable[] parts) {
        this.text = text;
        this.parts = parts;
    }

    /** Whether texts are replayed (the page's {@code ?textreplay=game} draws them the game's way, to compare). */
    public static void setEnabled(boolean on) {
        enabled = on;
    }

    /**
     * {@code text} to keep: replayed if it can be (see the class's description), else as it is.
     * {@code text} is a layout kept from frame to frame, its parts fixed.
     */
    static Font.PreparedText of(Font.PreparedText text) {
        if (!enabled) {
            return text;
        }
        List<TextRenderable> parts = new ArrayList<>();
        text.visit(new Font.GlyphVisitor() {
            @Override
            public void acceptRenderable(TextRenderable renderable) {
                parts.add(renderable);
            }
        });
        for (TextRenderable part : parts) {
            if (part instanceof PlainTextRenderable) {
                return text;
            }
            for (Font.DisplayMode mode : MODES) {
                if (!part.renderType(mode).canConsolidateConsecutiveGeometry()) {
                    return text;
                }
            }
        }
        return new TextReplay(text, parts.toArray(new TextRenderable[0]));
    }

    @Override
    public void visit(Font.GlyphVisitor visitor) {
        if (parts.length == 0) {
            return;
        }
        // The head is the first run: asked for its render type, it learns how the text is drawn and
        // picks that way's recording; the visitor then has it write that run.
        current = null;
        visitor.acceptRenderable(head);
        Recording recording = current;
        if (recording == null) {
            return;
        }
        for (int i = 1; i < recording.runs.length; i++) {
            visitor.acceptRenderable(recording.runs[i]);
        }
    }

    @Override
    public @Nullable ScreenRectangle bounds() {
        return text.bounds();
    }

    @SuppressWarnings("EnumOrdinal") // the modes index their recordings, in a fixed-size array
    private Recording recording(Font.DisplayMode mode) {
        Recording recording = recordings[mode.ordinal()];
        if (recording == null) {
            recording = RECORDER.record(parts, mode);
            recordings[mode.ordinal()] = recording;
        }
        return recording;
    }

    /** The first run, standing in for the text until the visitor says how it's drawn. */
    private final class Head implements TextRenderable {
        @Override
        public RenderType renderType(Font.DisplayMode mode) {
            Recording recording = recording(mode);
            current = recording;
            return recording.runs[0].type;
        }

        @Override
        public void render(Matrix4fc pose, VertexConsumer buffer, int light, boolean flat) {
            Recording recording = current;
            if (recording != null) {
                recording.runs[0].render(pose, buffer, light, flat);
            }
        }

        @Override
        public GpuTextureView textureView() {
            return parts[0].textureView();
        }

        @Override
        public GuiPipeline guiPipeline() {
            return parts[0].guiPipeline();
        }

        @Override
        public float left() {
            return parts[0].left();
        }

        @Override
        public float top() {
            return parts[0].top();
        }

        @Override
        public float right() {
            return parts[0].right();
        }

        @Override
        public float bottom() {
            return parts[0].bottom();
        }
    }

    /** A text's vertices for one way of drawing, as runs of one render type each. */
    static final class Recording {
        final Run[] runs;
        /** Per vertex: x, y, z in the text's space. */
        final float[] positions;
        /** Per vertex: u, v. */
        final float[] uvs;

        final int[] colors;
        /** Per vertex, or null if every vertex takes the light the text is drawn with. */
        final int @Nullable [] lights;

        Recording(Run[] runs, float[] positions, float[] uvs, int[] colors, int @Nullable [] lights) {
            this.runs = runs;
            this.positions = positions;
            this.uvs = uvs;
            this.colors = colors;
            this.lights = lights;
        }
    }

    /** A run of vertices of one render type: one draw's worth for the visitor. */
    static final class Run implements TextRenderable {
        final RenderType type;
        final int from;
        final int to;
        private final TextRenderable first;
        private @Nullable Recording recording;

        Run(RenderType type, int from, int to, TextRenderable first) {
            this.type = type;
            this.from = from;
            this.to = to;
            this.first = first;
        }

        @Override
        public RenderType renderType(Font.DisplayMode mode) {
            return type;
        }

        /**
         * Writes the run's vertices placed by {@code pose}, as the game's {@code addVertex(pose, x, y,
         * z)} places them. Hot path.
         */
        @Override
        public void render(Matrix4fc pose, VertexConsumer buffer, int light, boolean flat) {
            Recording r = recording;
            if (r == null) {
                return;
            }
            float m00 = pose.m00();
            float m01 = pose.m01();
            float m02 = pose.m02();
            float m10 = pose.m10();
            float m11 = pose.m11();
            float m12 = pose.m12();
            float m20 = pose.m20();
            float m21 = pose.m21();
            float m22 = pose.m22();
            float m30 = pose.m30();
            float m31 = pose.m31();
            float m32 = pose.m32();
            BufferBuilder builder = GlyphQuads.textBuilder(buffer);
            float[] positions = r.positions;
            float[] uvs = r.uvs;
            int[] colors = r.colors;
            int[] lights = r.lights;
            // A quad's corners share their z: its terms are worked out once a quad, as the game's
            // innermost fused multiply-add adds them.
            float lastZ = Float.NaN;
            float tx = 0.0F;
            float ty = 0.0F;
            float tz = 0.0F;
            for (int v = from; v < to; v++) {
                float x = positions[v * 3];
                float y = positions[v * 3 + 1];
                float z = positions[v * 3 + 2];
                if (Float.floatToRawIntBits(z) != Float.floatToRawIntBits(lastZ)) {
                    lastZ = z;
                    tx = Math.fma(m20, z, m30);
                    ty = Math.fma(m21, z, m31);
                    tz = Math.fma(m22, z, m32);
                }
                float px = Math.fma(m00, x, Math.fma(m10, y, tx));
                float py = Math.fma(m01, x, Math.fma(m11, y, ty));
                float pz = Math.fma(m02, x, Math.fma(m12, y, tz));
                int vertexLight = lights == null || lights[v] == LIGHT_MARK ? light : lights[v];
                if (builder != null) {
                    builder.incariVertex(px, py, pz, colors[v], uvs[v * 2], uvs[v * 2 + 1], vertexLight);
                } else {
                    buffer.addVertex(px, py, pz)
                            .setColor(colors[v])
                            .setUv(uvs[v * 2], uvs[v * 2 + 1])
                            .setLight(vertexLight);
                }
            }
        }

        @Override
        public GpuTextureView textureView() {
            return first.textureView();
        }

        @Override
        public GuiPipeline guiPipeline() {
            return first.guiPipeline();
        }

        @Override
        public float left() {
            return first.left();
        }

        @Override
        public float top() {
            return first.top();
        }

        @Override
        public float right() {
            return first.right();
        }

        @Override
        public float bottom() {
            return first.bottom();
        }
    }

    /**
     * Takes the vertices a text's parts write, as a vertex consumer: positions as given (the pose is
     * {@link #RECORDING_POSE}, which the parts pass back to it), color, texture and light. A font
     * sheet's glyphs and effects write nothing else; anything else is refused.
     */
    static final class Recorder implements VertexConsumer {
        private float[] positions = new float[3 * 256];
        private float[] uvs = new float[2 * 256];
        private int[] colors = new int[256];
        private int[] lights = new int[256];
        /** Vertices recorded; the last one is being filled. */
        private int count;

        private final List<Run> runs = new ArrayList<>();
        private @Nullable RenderType runType;
        private int runFrom;
        private @Nullable TextRenderable runFirst;

        @SuppressWarnings("ReferenceEquality") // a run is what the game merges: the same render type object
        Recording record(TextRenderable[] parts, Font.DisplayMode mode) {
            count = 0;
            runs.clear();
            runType = null;
            for (TextRenderable part : parts) {
                RenderType type = part.renderType(mode);
                if (type != runType) {
                    endRun();
                    runType = type;
                    runFrom = count;
                    runFirst = part;
                }
                part.render(RECORDING_POSE, this, LIGHT_MARK, false);
            }
            endRun();
            boolean allMarked = true;
            for (int v = 0; v < count && allMarked; v++) {
                allMarked = lights[v] == LIGHT_MARK;
            }
            Recording recording = new Recording(
                    runs.toArray(new Run[0]),
                    Arrays.copyOf(positions, count * 3),
                    Arrays.copyOf(uvs, count * 2),
                    Arrays.copyOf(colors, count),
                    allMarked ? null : Arrays.copyOf(lights, count));
            for (Run run : recording.runs) {
                run.recording = recording;
            }
            runs.clear();
            runFirst = null;
            return recording;
        }

        private void endRun() {
            RenderType type = runType;
            TextRenderable first = runFirst;
            if (type != null && first != null) {
                runs.add(new Run(type, runFrom, count, first));
            }
        }

        @Override
        @SuppressWarnings("ReferenceEquality") // the recorder's own pose, handed back
        public VertexConsumer addVertex(Matrix4fc pose, float x, float y, float z) {
            if (pose != RECORDING_POSE) {
                throw new IllegalStateException("A text part placed a vertex by its own pose");
            }
            return addVertex(x, y, z);
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            if (count == colors.length) {
                int size = count * 2;
                positions = Arrays.copyOf(positions, size * 3);
                uvs = Arrays.copyOf(uvs, size * 2);
                colors = Arrays.copyOf(colors, size);
                lights = Arrays.copyOf(lights, size);
            }
            positions[count * 3] = x;
            positions[count * 3 + 1] = y;
            positions[count * 3 + 2] = z;
            uvs[count * 2] = 0.0F;
            uvs[count * 2 + 1] = 0.0F;
            colors[count] = 0;
            lights[count] = LIGHT_MARK;
            count++;
            return this;
        }

        @Override
        public VertexConsumer setColor(int color) {
            colors[count - 1] = color;
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            return setColor((a & 0xFF) << 24 | (r & 0xFF) << 16 | (g & 0xFF) << 8 | (b & 0xFF));
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            uvs[(count - 1) * 2] = u;
            uvs[(count - 1) * 2 + 1] = v;
            return this;
        }

        @Override
        public VertexConsumer setLight(int packedLightCoords) {
            lights[count - 1] = packedLightCoords;
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return setLight((v & 0xFFFF) << 16 | (u & 0xFFFF));
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            throw new UnsupportedOperationException("A text part set an overlay");
        }

        @Override
        public VertexConsumer setUv3(float u, float v) {
            throw new UnsupportedOperationException("A text part set a third texture");
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            throw new UnsupportedOperationException("A text part set a normal");
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            throw new UnsupportedOperationException("A text part set a line width");
        }
    }
}
