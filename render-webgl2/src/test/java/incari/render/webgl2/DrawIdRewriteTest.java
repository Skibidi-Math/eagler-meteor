package incari.render.webgl2;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class DrawIdRewriteTest {

    // The shape SPIRV-Cross gives the multi-draw terrain vertex shader.
    private static final String TERRAIN = """
            #version 300 es

            layout(std140) uniform Projection
            {
                mat4 ProjMat;
            } incari_ubo_Projection;

            layout(location = 0) in vec3 Position;
            layout(location = 4) in ivec3 ChunkPosition;
            out float incari_io_0;
            layout(location = 5) in float ChunkVisibility;

            void main()
            {
                vec3 pos = Position + vec3(ChunkPosition);
                incari_io_0 = ChunkVisibility;
            }
            """;

    @Test
    void instanceInputsReadTheSubDrawsRow() {
        String rewritten = DrawIdRewrite.rewrite(
                TERRAIN,
                List.of(
                        new DrawIdRewrite.Input("ChunkPosition", 0, DrawIdRewrite.Kind.INT),
                        new DrawIdRewrite.Input("ChunkVisibility", 3, DrawIdRewrite.Kind.FLOAT)));

        assertThat(rewritten)
                .startsWith("""
                        #version 300 es
                        #extension GL_ANGLE_multi_draw : require
                        layout(std140) uniform IncariDrawRows
                        {
                            highp ivec4 incari_draw_rows[1024];
                        };
                        """)
                .contains("#define ChunkPosition (ivec3(incari_draw_rows[gl_DrawID * 2].xyz))")
                .contains("#define ChunkVisibility (float(intBitsToFloat(incari_draw_rows[gl_DrawID * 2].w)))")
                .contains("layout(location = 0) in vec3 Position;")
                .doesNotContain("in ivec3 ChunkPosition")
                .doesNotContain("in float ChunkVisibility");
    }

    @Test
    void inputsPastTheFirstVectorReadTheRowsSecond() {
        // 26.4's section entry: where the section's faces and quad table start, after origin and fade.
        String glsl = "#version 300 es\nlayout(location = 6) in ivec2 BufferStartOffsets;\nvoid main() {}\n";

        String rewritten = DrawIdRewrite.rewrite(
                glsl, List.of(new DrawIdRewrite.Input("BufferStartOffsets", 4, DrawIdRewrite.Kind.INT)));

        assertThat(rewritten).contains("#define BufferStartOffsets (ivec2(incari_draw_rows[gl_DrawID * 2 + 1].xy))");
    }

    @Test
    void inputsMayNotCrossVectors() {
        assertThat(DrawIdRewrite.fits(4, 2)).isTrue();
        assertThat(DrawIdRewrite.fits(3, 1)).isTrue();
        assertThat(DrawIdRewrite.fits(3, 2)).isFalse();
        assertThat(DrawIdRewrite.fits(6, 3)).isFalse();
        assertThat(DrawIdRewrite.fits(8, 1)).isFalse();
    }

    @Test
    void unsignedInputsConvert() {
        String glsl = "#version 300 es\nlayout(location = 2) in highp uvec2 Pair;\nvoid main() {}\n";

        String rewritten =
                DrawIdRewrite.rewrite(glsl, List.of(new DrawIdRewrite.Input("Pair", 1, DrawIdRewrite.Kind.UINT)));

        assertThat(rewritten).contains("#define Pair (uvec2(uvec2(incari_draw_rows[gl_DrawID * 2].yz)))");
    }

    @Test
    void refusesWhatDoesntFitOrIsntThere() {
        assertThatThrownBy(() -> DrawIdRewrite.rewrite(
                        TERRAIN, List.of(new DrawIdRewrite.Input("ChunkPosition", 2, DrawIdRewrite.Kind.INT))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> DrawIdRewrite.rewrite(
                        TERRAIN, List.of(new DrawIdRewrite.Input("Missing", 0, DrawIdRewrite.Kind.INT))))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
