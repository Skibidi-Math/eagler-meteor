package incari.client.render;

import static org.assertj.core.api.Assertions.assertThat;

import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.vertex.VertexConsumer;
import incari.client.testing.TestPlatform;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.GlyphRenderTypes;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.font.glyphs.BakedSheetGlyph;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * {@link TextReplay} writes what the game's glyphs and effects write: the same vertices, to the bit,
 * under the same render types in the same order, however the text is posed, lit and drawn.
 */
class TextReplayTest {

    @BeforeAll
    static void platform() {
        TestPlatform.install();
    }

    private static final GlyphRenderTypes SHEET =
            GlyphRenderTypes.createForColorTexture(Identifier.withDefaultNamespace("sheet"));
    private static final GlyphRenderTypes OTHER_SHEET =
            GlyphRenderTypes.createForColorTexture(Identifier.withDefaultNamespace("other"));

    private static BakedSheetGlyph glyph(GlyphRenderTypes types, float left, float u0) {
        return new BakedSheetGlyph(
                GlyphInfo.simple(6.0F), types, null, u0, u0 + 0.0625F, 0.25F, 0.3125F, left, left + 5.0F, -1.0F, 7.0F);
    }

    /** A layout: a background, glyphs in two sheets (plain, shadowed, bold, italic), an underline. */
    private static Font.PreparedText layout() {
        BakedSheetGlyph a = glyph(SHEET, 0.0F, 0.0F);
        BakedSheetGlyph b = glyph(SHEET, 0.5F, 0.125F);
        BakedSheetGlyph c = glyph(OTHER_SHEET, 0.25F, 0.5F);
        List<TextRenderable> parts = List.of(
                a.createEffect(-1.0F, -1.0F, 40.0F, 9.0F, -0.01F, 0x40000000, 0, 0.0F),
                a.createGlyph(0.0F, 0.0F, 0xFFFFFFFF, 0, Style.EMPTY, 1.0F, 1.0F),
                b.createGlyph(6.0F, 0.0F, 0xFFFF5555, 0xFF3F1515, Style.EMPTY, 1.0F, 1.0F),
                c.createGlyph(12.0F, 0.0F, 0xC0FFFF55, 0, Style.EMPTY.withBold(true), 1.0F, 1.0F),
                c.createGlyph(
                        19.0F,
                        0.0F,
                        0xFF55FF55,
                        0xFF153F15,
                        Style.EMPTY.withItalic(true).withBold(true),
                        1.0F,
                        1.0F),
                a.createGlyph(26.0F, 0.0F, 0xFFFFFFFF, 0, Style.EMPTY, 1.0F, 1.0F),
                a.createEffect(0.0F, 8.0F, 32.0F, 9.0F, 0.01F, 0xFFFFFFFF, 0xFF3F3F3F, 1.0F));
        return new Font.PreparedText() {
            @Override
            public void visit(Font.GlyphVisitor visitor) {
                visitor.acceptEffect(parts.get(0));
                for (int i = 1; i < parts.size() - 1; i++) {
                    visitor.acceptGlyph((TextRenderable.Styled) parts.get(i));
                }
                visitor.acceptEffect(parts.getLast());
            }

            @Override
            public @Nullable ScreenRectangle bounds() {
                return null;
            }
        };
    }

    @Test
    void replaysTheGamesVerticesInEveryModePoseAndLight() {
        Font.PreparedText game = layout();
        Font.PreparedText replay = TextReplay.of(game);
        assertThat(replay).isInstanceOf(TextReplay.class);
        Matrix4f[] poses = {
            new Matrix4f(),
            new Matrix4f().translate(-3.25F, 71.5F, 12.0F).rotateY(0.7F).scale(-0.025F, -0.025F, 0.025F),
            new Matrix4f()
                    .translate(1000.5F, -20.0F, -7.75F)
                    .rotateXYZ(0.3F, -1.1F, 0.2F)
                    .scale(0.0104F)
        };
        int[] lights = {0xF000F0, 0x500020, 0};
        for (Font.DisplayMode mode : Font.DisplayMode.values()) {
            for (Matrix4f pose : poses) {
                for (int light : lights) {
                    // Twice: the first visit records, the second replays what was kept.
                    for (int pass = 0; pass < 2; pass++) {
                        assertThat(draw(replay, mode, pose, light))
                                .as("%s, light %x, pass %d", mode, light, pass)
                                .containsExactlyElementsOf(draw(game, mode, pose, light));
                    }
                }
            }
        }
    }

    @Test
    void emptyTextDrawsNothing() {
        Font.PreparedText empty = new Font.PreparedText() {
            @Override
            public void visit(Font.GlyphVisitor visitor) {}

            @Override
            public @Nullable ScreenRectangle bounds() {
                return null;
            }
        };
        assertThat(draw(TextReplay.of(empty), Font.DisplayMode.NORMAL, new Matrix4f(), 0))
                .isEmpty();
    }

    /**
     * What {@code text} writes drawn as the game's world text draws it ({@code TextFeatureRenderer}'s
     * glyph renderer): each vertex as {@code "render type: vertex"}.
     */
    private static List<String> draw(Font.PreparedText text, Font.DisplayMode mode, Matrix4fc pose, int light) {
        List<String> out = new ArrayList<>();
        text.visit(new Font.GlyphVisitor() {
            @Override
            public void acceptRenderable(TextRenderable renderable) {
                RenderType type = renderable.renderType(mode);
                renderable.render(pose, new Writer(type, out), light, false);
            }
        });
        return out;
    }

    /** The vertices a builder receives, after {@code BufferBuilder}'s own transform ({@link VertexMath}). */
    private static final class Writer implements VertexConsumer {
        private final RenderType type;
        private final List<String> out;
        private String vertex = "";

        Writer(RenderType type, List<String> out) {
            this.type = type;
            this.out = out;
        }

        @Override
        public VertexConsumer addVertex(Matrix4fc pose, float x, float y, float z) {
            return VertexMath.addVertex(this, pose, x, y, z);
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            vertex = type + ": " + Float.floatToRawIntBits(x) + " " + Float.floatToRawIntBits(y) + " "
                    + Float.floatToRawIntBits(z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int color) {
            vertex += " color " + color;
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            throw new AssertionError();
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            vertex += " uv " + Float.floatToRawIntBits(u) + " " + Float.floatToRawIntBits(v);
            return this;
        }

        @Override
        public VertexConsumer setLight(int packedLight) {
            out.add(vertex + " light " + packedLight);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            throw new AssertionError();
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            throw new AssertionError();
        }

        @Override
        public VertexConsumer setUv3(float u, float v) {
            throw new AssertionError();
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            throw new AssertionError();
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            throw new AssertionError();
        }
    }
}
