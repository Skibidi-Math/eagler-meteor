package incari.render.webgl2;

import static org.assertj.core.api.Assertions.assertThat;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Each attachment is cleared in the first subpass that draws into it, on its draw buffer there. */
class SubpassClearsTest {

    @Test
    void aSimplePassClearsEverythingInItsOnlySubpass() {
        RenderPassLayout layout = RenderPassLayout.simple("main", GpuFormat.RGBA8_UNORM, GpuFormat.D32_FLOAT);
        SubpassClears clears = SubpassClears.of(layout);
        assertThat(clears.colors(0)).containsExactly(0, 0);
        assertThat(clears.depth(0)).isEqualTo(1);
        assertThat(clears.undrawn()).isEmpty();
    }

    /** The game's OIT pass's shape (RenderPassLayouts.OIT): attachments first drawn in later subpasses. */
    @Test
    void laterSubpassesClearWhatTheyFirstDrawInto() {
        RenderPassLayout.Builder builder = RenderPassLayout.builder("OIT");
        var color = builder.withAttachment(GpuFormat.RGBA8_UNORM);
        var depth = builder.withAttachment(GpuFormat.D32_FLOAT);
        var bounds = builder.withAttachment(GpuFormat.RGBA32_FLOAT);
        builder.withSubpass("bounds").withColorAttachment(bounds).withDepthAttachment(depth);
        var culled = builder.withAttachment(GpuFormat.RGBA32_FLOAT);
        builder.withSubpass("cull")
                .withInputAttachment(bounds)
                .withColorAttachment(culled)
                .withDepthAttachment(depth);
        List<RenderPassLayout.Builder.Attachment> bins = builder.withAttachments(GpuFormat.RGBA16_FLOAT, 2);
        builder.withSubpass("bins")
                .withInputAttachment(culled)
                .withColorAttachments(bins)
                .withDepthAttachment(depth);
        builder.withSubpass("composite")
                .withInputAttachment(culled)
                .withInputAttachments(bins)
                .withColorAttachment(color)
                .withDepthAttachment(depth);
        var unused = builder.withAttachment(GpuFormat.RGBA8_UNORM);
        builder.withSubpass("reads").withInputAttachment(unused).withColorAttachment(color);
        SubpassClears clears = SubpassClears.of(builder.build());

        assertThat(clears.colors(0)).containsExactly(2, 0);
        assertThat(clears.depth(0)).isEqualTo(1);
        assertThat(clears.colors(1)).containsExactly(3, 0);
        assertThat(clears.depth(1)).isEqualTo(RenderPassLayout.ATTACHMENT_UNUSED);
        // The two bins, on draw buffers 0 and 1.
        assertThat(clears.colors(2)).containsExactly(4, 0, 5, 1);
        assertThat(clears.colors(3)).containsExactly(0, 0);
        assertThat(clears.colors(4)).isEmpty();
        assertThat(clears.undrawn()).containsExactly(6);
    }
}
