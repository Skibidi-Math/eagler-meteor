package meteorport.features.watermark;

import incari.framework.hud.Anchor;
import incari.framework.hud.HudCanvas;
import incari.framework.hud.HudElement;
import incari.framework.setting.StringSetting;
import java.util.ArrayList;
import java.util.List;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Watermark: one line of text on the HUD, DupersUnited's Watermark.
 *
 * <p>The mod's default text carries Minecraft's color codes ({@code §bDupersUnited §7(discord.gg/dupes)}),
 * and its draw keeps them: the line renders in segments, one color per code. The port draws the
 * same way — the setting keeps the codes the mod ships, the draw parses them into colors (and
 * {@code &} into {@code §}, the mod's own rewrite) — so a tutorial's default watermark looks the
 * same. A code the parser doesn't know renders as white.
 */
public final class Watermark extends MeteorModule {

    private final StringSetting text = settings()
            .add(new StringSetting("text", "Text", "\u00a7bDupersUnited \u00a77(discord.gg/dupes)"))
            .describedAs("The line the HUD shows; \u00a7 codes color it, & means \u00a7 like the mod.");

    /** On as the mod ships it, until a profile says otherwise. */
    public Watermark() {
        super("watermark", "Watermark", "Adds a watermark to your HUD.", MeteorCategory.HUD);
        setEnabled(true);
        hud(new Line());
    }

    /** The text the mod's draw would show: {@code &} rewritten to {@code §} first. */
    String shownText() {
        return text.get().replace("&", "\u00a7");
    }

    private static int colorFor(char code) {
        return switch (code) {
            case '0' -> 0xFF000000;
            case '1' -> 0xFF0000AA;
            case '2' -> 0xFF00AA00;
            case '3' -> 0xFF00AAAA;
            case '4' -> 0xFFAA0000;
            case '5' -> 0xFFAA00AA;
            case '6' -> 0xFFFFAA00;
            case '7' -> 0xFFAAAAAA;
            case '8' -> 0xFF555555;
            case '9' -> 0xFF5555FF;
            case 'a' -> 0xFF55FF55;
            case 'b' -> 0xFF55FFFF;
            case 'c' -> 0xFFFF5555;
            case 'd' -> 0xFFFF55FF;
            case 'e' -> 0xFFFFFF55;
            case 'f' -> 0xFFFFFFFF;
            default -> 0;
        };
    }

    private final class Line extends HudElement {

        private Line() {
            super("watermark", "Watermark", Anchor.TOP_LEFT, 2, 2);
        }

        @Override
        public int width(HudCanvas canvas) {
            return plainWidth(canvas, shownText());
        }

        @Override
        public int height(HudCanvas canvas) {
            return canvas.lineHeight();
        }

        @Override
        public void draw(HudCanvas canvas) {
            drawColored(canvas, shownText());
        }
    }

    /** One color run of the line: the text to draw, and its {@code 0xAARRGGBB}. */
    record Run(String text, int color) {}

    /** The color a Minecraft format code names, or 0 for one the parser doesn't know. */
    static int colorFor(char code) {
        return switch (code) {
            case '0' -> 0xFF000000;
            case '1' -> 0xFF0000AA;
            case '2' -> 0xFF00AA00;
            case '3' -> 0xFF00AAAA;
            case '4' -> 0xFFAA0000;
            case '5' -> 0xFFAA00AA;
            case '6' -> 0xFFFFAA00;
            case '7' -> 0xFFAAAAAA;
            case '8' -> 0xFF555555;
            case '9' -> 0xFF5555FF;
            case 'a' -> 0xFF55FF55;
            case 'b' -> 0xFF55FFFF;
            case 'c' -> 0xFFFF5555;
            case 'd' -> 0xFFFF55FF;
            case 'e' -> 0xFFFFFF55;
            case 'f' -> 0xFFFFFFFF;
            default -> 0;
        };
    }

    /** The line as color runs: the mod's segment draw, parsed once. */
    static List<Run> runs(String colored) {
        List<Run> out = new ArrayList<>();
        int color = 0;
        int i = 0;
        while (i < colored.length()) {
            char c = colored.charAt(i);
            if (c == '\u00a7' && i + 1 < colored.length()) {
                color = colorFor(colored.charAt(i + 1));
                i += 2;
                continue;
            }
            int start = i;
            while (i < colored.length() && colored.charAt(i) != '\u00a7') {
                i++;
            }
            if (i > start) {
                out.add(new Run(colored.substring(start, i), color == 0 ? 0xFFFFFFFF : color));
            }
        }
        return out;
    }

    /** The width of the segments the draw paints, so the element's box holds still. */
    static int plainWidth(HudCanvas canvas, String colored) {
        int width = 0;
        for (Run run : runs(colored)) {
            width += canvas.textWidth(run.text());
        }
        return width;
    }

    /** Draws the line one color run at a time, the mod's segment draw. */
    static void drawColored(HudCanvas canvas, String colored) {
        int x = 0;
        for (Run run : runs(colored)) {
            canvas.text(run.text(), x, 0, run.color());
            x += canvas.textWidth(run.text());
        }
    }
}
