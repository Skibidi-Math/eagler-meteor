package incari.render.webgl2;

import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import java.util.ArrayList;
import java.util.List;

/**
 * Where a render pass's attachments are cleared: each in the first subpass that draws into it,
 * through that subpass's own framebuffer ({@code clearBuffer*} on its draw buffer), so a pass's
 * clears cost no framebuffer binds of their own. Nothing reads an attachment before the first
 * subpass that draws into it, so clearing it then is the same as clearing it as the pass begins.
 * An attachment no subpass draws into is cleared alone, as the pass begins. Worked out once per
 * layout. Pure: no WebGL.
 */
final class SubpassClears {

    private final int[][] colors;
    private final int[] depths;
    private final int[] undrawn;

    private SubpassClears(int[][] colors, int[] depths, int[] undrawn) {
        this.colors = colors;
        this.depths = depths;
        this.undrawn = undrawn;
    }

    static SubpassClears of(RenderPassLayout layout) {
        int attachments = layout.attachmentFormats().size();
        boolean[] drawn = new boolean[attachments];
        List<RenderPassLayout.Subpass> subpasses = layout.subpasses();
        int[][] colors = new int[subpasses.size()][];
        int[] depths = new int[subpasses.size()];
        for (int s = 0; s < subpasses.size(); s++) {
            RenderPassLayout.Subpass subpass = subpasses.get(s);
            List<Integer> pairs = new ArrayList<>();
            for (int i = 0; i < subpass.colorAttachments().size(); i++) {
                int attachment = subpass.colorAttachments().getByte(i);
                if (attachment != RenderPassLayout.ATTACHMENT_UNUSED && !drawn[attachment]) {
                    drawn[attachment] = true;
                    pairs.add(attachment);
                    pairs.add(i);
                }
            }
            colors[s] = pairs.stream().mapToInt(Integer::intValue).toArray();
            int depth = subpass.depthStencilAttachment();
            if (depth != RenderPassLayout.ATTACHMENT_UNUSED && !drawn[depth]) {
                drawn[depth] = true;
                depths[s] = depth;
            } else {
                depths[s] = RenderPassLayout.ATTACHMENT_UNUSED;
            }
        }
        List<Integer> rest = new ArrayList<>();
        for (int i = 0; i < attachments; i++) {
            if (!drawn[i]) {
                rest.add(i);
            }
        }
        return new SubpassClears(
                colors, depths, rest.stream().mapToInt(Integer::intValue).toArray());
    }

    /**
     * The color attachments subpass {@code subpass} clears, as pairs: the pass's attachment index,
     * then its draw buffer in the subpass's framebuffer.
     */
    int[] colors(int subpass) {
        return colors[subpass];
    }

    /** The depth (and stencil) attachment subpass {@code subpass} clears, or {@link RenderPassLayout#ATTACHMENT_UNUSED}. */
    int depth(int subpass) {
        return depths[subpass];
    }

    /** The attachments no subpass draws into, cleared alone as the pass begins. */
    int[] undrawn() {
        return undrawn;
    }
}
