package incari.render.webgl2;

import static org.teavm.jso.webgl.WebGL2RenderingContext.COLOR_ATTACHMENT0;
import static org.teavm.jso.webgl.WebGL2RenderingContext.DRAW_FRAMEBUFFER;
import static org.teavm.jso.webgl.WebGL2RenderingContext.FRAMEBUFFER_COMPLETE;
import static org.teavm.jso.webgl.WebGL2RenderingContext.NONE;

import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.teavm.jso.webgl.WebGL2RenderingContext;
import org.teavm.jso.webgl.WebGLFramebuffer;

/**
 * Framebuffer objects by the textures and levels attached to them. The game names its render
 * targets per pass, and WebGL needs a framebuffer object for each combination; making one per pass
 * would allocate and validate every frame, so they're kept until one of their textures closes.
 *
 * <p>Finding one doesn't allocate in the common case: each subpass remembers the attachments it
 * was last bound with and their framebuffer ({@link #bindSubpass}), and each texture level its
 * single-attachment one ({@link #bindSingle}). The game draws into the same targets frame after
 * frame.
 */
final class Framebuffers {

    /** One attachment: a texture's mip level. Textures compare by identity. */
    record Attachment(WebGl2Texture texture, int level) {
        static @Nullable Attachment of(@Nullable WebGl2TextureView view) {
            return view == null ? null : new Attachment(view.glTexture(), view.baseMipLevel());
        }
    }

    private record Key(
            List<@Nullable Attachment> colors, @Nullable Attachment depth) {}

    /**
     * A framebuffer object, and whether its draw buffers are set. They're the framebuffer's own
     * state and follow from its attachments, so they're set once, the first time it's bound to
     * draw into: setting them on every bind was 3% of the fly-through on the floor stand-in.
     */
    private static final class Entry {
        final WebGLFramebuffer framebuffer;
        final int[] drawBuffers;
        boolean drawBuffersSet;

        Entry(WebGLFramebuffer framebuffer, int[] drawBuffers) {
            this.framebuffer = framebuffer;
            this.drawBuffers = drawBuffers;
        }
    }

    /** What a subpass was last bound with: its attachments' textures and levels, and their framebuffer. */
    private static final class SubpassMemo {
        final @Nullable WebGl2Texture[] textures;
        final int[] levels;

        @Nullable
        Entry entry;

        SubpassMemo(int attachments) {
            textures = new WebGl2Texture[attachments];
            levels = new int[attachments];
        }
    }

    private final WebGl2Device device;
    private final Map<Key, Entry> framebuffers = new HashMap<>();
    private final IdentityHashMap<RenderPassLayout.Subpass, SubpassMemo> subpasses = new IdentityHashMap<>();
    /** Each texture's single-attachment framebuffers, by level. */
    private final IdentityHashMap<WebGl2Texture, @Nullable Entry[]> singles = new IdentityHashMap<>();

    Framebuffers(WebGl2Device device) {
        this.device = device;
    }

    /**
     * Binds the draw framebuffer of {@code subpass}'s color and depth attachments, which are
     * {@code views} by the pass's attachment indices. Hot path: no allocation when the subpass
     * draws into the same textures as when it was last bound.
     */
    void bindSubpass(RenderPassLayout.Subpass subpass, List<RenderPassDescriptor.Attachment> views) {
        int colorCount = subpass.colorAttachments().size();
        SubpassMemo memo = subpasses.get(subpass);
        if (memo == null) {
            memo = new SubpassMemo(colorCount + 1);
            subpasses.put(subpass, memo);
        }
        Entry entry = memo.entry;
        if (entry != null) {
            for (int i = 0; i <= colorCount; i++) {
                int attachment =
                        i < colorCount ? subpass.colorAttachments().getByte(i) : subpass.depthStencilAttachment();
                WebGl2TextureView view = attachment == RenderPassLayout.ATTACHMENT_UNUSED
                        ? null
                        : (WebGl2TextureView) views.get(attachment).textureView();
                if (view == null
                        ? memo.textures[i] != null
                        : memo.textures[i] != view.glTexture() || memo.levels[i] != view.baseMipLevel()) {
                    entry = null;
                    break;
                }
            }
        }
        if (entry == null) {
            List<@Nullable Attachment> colors = new ArrayList<>(colorCount);
            for (int i = 0; i < colorCount; i++) {
                int attachment = subpass.colorAttachments().getByte(i);
                colors.add(
                        attachment == RenderPassLayout.ATTACHMENT_UNUSED
                                ? null
                                : Attachment.of((WebGl2TextureView)
                                        views.get(attachment).textureView()));
            }
            int depthIndex = subpass.depthStencilAttachment();
            Attachment depth = depthIndex == RenderPassLayout.ATTACHMENT_UNUSED
                    ? null
                    : Attachment.of((WebGl2TextureView) views.get(depthIndex).textureView());
            entry = entry(DRAW_FRAMEBUFFER, colors, depth);
            for (int i = 0; i < colorCount; i++) {
                Attachment color = colors.get(i);
                memo.textures[i] = color == null ? null : color.texture();
                memo.levels[i] = color == null ? 0 : color.level();
            }
            memo.textures[colorCount] = depth == null ? null : depth.texture();
            memo.levels[colorCount] = depth == null ? 0 : depth.level();
            memo.entry = entry;
        }
        bindEntry(DRAW_FRAMEBUFFER, entry);
    }

    private Entry entry(int target, List<@Nullable Attachment> colors, @Nullable Attachment depth) {
        WebGL2RenderingContext gl = device.gl();
        Key key = new Key(colors, depth);
        Entry entry = framebuffers.get(key);
        if (entry == null) {
            WebGLFramebuffer framebuffer = gl.createFramebuffer();
            gl.bindFramebuffer(target, framebuffer);
            for (int i = 0; i < colors.size(); i++) {
                Attachment color = colors.get(i);
                if (color != null) {
                    gl.framebufferTexture2D(
                            target,
                            COLOR_ATTACHMENT0 + i,
                            color.texture().imageTarget(0),
                            color.texture().handle(),
                            color.level());
                }
            }
            if (depth != null) {
                gl.framebufferTexture2D(
                        target,
                        GlFormats.attachment(depth.texture().getFormat()),
                        depth.texture().imageTarget(0),
                        depth.texture().handle(),
                        depth.level());
            }
            int status = gl.checkFramebufferStatus(target);
            if (status != FRAMEBUFFER_COMPLETE) {
                WebGl.error("[Incari] Framebuffer for " + describe(key) + " is incomplete (status 0x"
                        + Integer.toHexString(status) + ")");
            }
            int[] drawBuffers = new int[colors.size()];
            for (int i = 0; i < drawBuffers.length; i++) {
                drawBuffers[i] = colors.get(i) != null ? COLOR_ATTACHMENT0 + i : NONE;
            }
            entry = new Entry(framebuffer, drawBuffers);
            framebuffers.put(key, entry);
        }
        return entry;
    }

    private void bindEntry(int target, Entry entry) {
        WebGL2RenderingContext gl = device.gl();
        gl.bindFramebuffer(target, entry.framebuffer);
        if (target == DRAW_FRAMEBUFFER && !entry.drawBuffersSet) {
            entry.drawBuffersSet = true;
            gl.drawBuffers(entry.drawBuffers);
        }
    }

    /** Binds a framebuffer with one attachment, to read from or clear. */
    void bindSingle(int target, WebGl2Texture texture, int level) {
        @Nullable Entry[] levels = singles.get(texture);
        if (levels == null || levels.length <= level) {
            @Nullable Entry[] grown = new Entry[Math.max(level + 1, texture.getMipLevels())];
            if (levels != null) {
                System.arraycopy(levels, 0, grown, 0, levels.length);
            }
            levels = grown;
            singles.put(texture, levels);
        }
        Entry entry = levels[level];
        if (entry == null) {
            Attachment attachment = new Attachment(texture, level);
            if (texture.getFormat().hasColorAspect()) {
                List<@Nullable Attachment> colors = new ArrayList<>(1);
                colors.add(attachment);
                entry = entry(target, colors, null);
            } else {
                entry = entry(target, List.of(), attachment);
            }
            levels[level] = entry;
        }
        bindEntry(target, entry);
    }

    /** Deletes every framebuffer {@code texture} is attached to; it's closing. */
    void forget(WebGl2Texture texture) {
        // The memos may hold the deleted framebuffers, or a new texture at the old one's place.
        subpasses.clear();
        singles.remove(texture);
        Iterator<Map.Entry<Key, Entry>> entries = framebuffers.entrySet().iterator();
        while (entries.hasNext()) {
            Map.Entry<Key, Entry> entry = entries.next();
            if (uses(entry.getKey(), texture)) {
                device.gl().deleteFramebuffer(entry.getValue().framebuffer);
                entries.remove();
            }
        }
    }

    private static boolean uses(Key key, WebGl2Texture texture) {
        Attachment depth = key.depth();
        if (depth != null && depth.texture() == texture) {
            return true;
        }
        for (Attachment color : key.colors()) {
            if (color != null && color.texture() == texture) {
                return true;
            }
        }
        return false;
    }

    private static String describe(Key key) {
        StringBuilder text = new StringBuilder();
        for (Attachment color : key.colors()) {
            text.append(
                            color == null
                                    ? "(none)"
                                    : color.texture().getLabel() + " "
                                            + color.texture().getFormat())
                    .append(", ");
        }
        Attachment depth = key.depth();
        text.append("depth ")
                .append(
                        depth == null
                                ? "(none)"
                                : depth.texture().getLabel() + " "
                                        + depth.texture().getFormat());
        return text.toString();
    }
}
