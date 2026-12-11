package incari.client.render;

import java.util.WeakHashMap;
import net.minecraft.client.gui.Font;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;
import org.jspecify.annotations.Nullable;

/**
 * Blank sign lines left out (ADR 0031). Each frame the game measures and submits every line of both
 * sides of every sign in view, blank ones too; most signs' backs are blank, and so are many front
 * lines. A blank line draws nothing (no glyph, no background: signs have none, and its outline is
 * the outline of no glyphs), so leaving it out changes nothing on screen.
 *
 * <p>Each line's width, measured every frame to centre it, is kept by the line (ADR 0084): a sign
 * keeps its lines' objects until its text changes, so the same object has the same width until the
 * fonts change.
 *
 * <p>Render thread only.
 */
public final class SignLines {

    /** Refuses the first character: {@code accept} then reports that a text had one. */
    private static final FormattedCharSink ANY = (position, style, codepoint) -> false;

    private static volatile boolean enabled = true;

    /** Widths kept at most; more, and they're all measured again. */
    private static final int MAX_WIDTHS = 4096;

    /** Lines' widths, by the line object (sign lines keep theirs); gone with their signs. */
    private static final WeakHashMap<FormattedCharSequence, Integer> WIDTHS = new WeakHashMap<>();

    private static @Nullable Font widthsFont;

    private SignLines() {}

    /** Hook ({@code AbstractSignRenderer.submitSignText}): {@code font.width(line)}, kept by the line. */
    @SuppressWarnings("ReferenceEquality") // the game's one font object
    public static int width(Font font, FormattedCharSequence line) {
        if (!enabled) {
            return font.width(line);
        }
        if (font != widthsFont || WIDTHS.size() >= MAX_WIDTHS) {
            WIDTHS.clear();
            widthsFont = font;
        }
        Integer width = WIDTHS.get(line);
        if (width == null) {
            width = font.width(line);
            WIDTHS.put(line, width);
        }
        return width;
    }

    /** The fonts may have changed (with {@link TextLayouts#clear}): every width is measured again. */
    static void clearWidths() {
        WIDTHS.clear();
    }

    /** Whether blank lines are left out (the page's {@code ?signs=game} turns it off, to compare). */
    public static void setEnabled(boolean on) {
        enabled = on;
    }

    /** Hook ({@code AbstractSignRenderer.submitSignText}): whether {@code line} can be left out. */
    @SuppressWarnings("ReferenceEquality") // The game's shared empty sequence.
    public static boolean skip(FormattedCharSequence line) {
        return enabled && (line == FormattedCharSequence.EMPTY || line.accept(ANY));
    }
}
