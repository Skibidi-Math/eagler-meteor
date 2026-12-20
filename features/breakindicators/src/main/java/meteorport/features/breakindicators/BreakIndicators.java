package meteorport.features.breakindicators;

import incari.framework.event.BlockBreak;
import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.ColorSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.util.RenderUtils;

/**
 * Break Indicators: shows how far along the block you are breaking is, Meteor's BreakIndicators.
 *
 * <p>The block-break event fires every mining tick with the block and its progress; the module
 * keeps the blocks still being mined in a small ring (a block whose progress stops refreshing
 * for {@code forget} ticks is dropped, as the game's destruction map drops them) and draws each
 * one as a box whose fill's alpha follows the progress, in a color that slides from the start
 * color to the end color the way Meteor lerps between its own.
 *
 * <p>Known gaps against Meteor 1:1: Meteor shrinks the box to the block's collision shape as the
 * break goes on and reads the destruction progress of other players' breaks from the client
 * world's map; the facade only reports the player's own break and the canvas takes whole block
 * corners, so the port shrinks with alpha instead of geometry. The packet-mine and
 * highway-builder integrations don't exist here.
 */
public final class BreakIndicators extends MeteorModule {

    private static final int MAX_BLOCKS = 8;

    private final int[] xs = new int[MAX_BLOCKS];
    private final int[] ys = new int[MAX_BLOCKS];
    private final int[] zs = new int[MAX_BLOCKS];
    private final float[] progress = new float[MAX_BLOCKS];
    private final long[] touched = new long[MAX_BLOCKS];
    private int used;

    private final IntSetting forget = settings()
            .integer("forget-after", "Forget after (ticks)", 1, 100, 20)
            .describedAs("How long a block stays drawn after its last break tick.");
    private final ColorSetting startColor = settings().add(new ColorSetting("start-color", "Start", 0x19FC19, true));
    private final ColorSetting endColor = settings().add(new ColorSetting("end-color", "End", 0xFF1919, true));

    public BreakIndicators() {
        super(
                "break-indicators",
                "Break Indicators",
                "Shows the progress of the block you are breaking.",
                MeteorCategory.RENDER);
        tickEveryTick();
        on(Events.BLOCK_BREAK, this::onBlockBreak);
        on(Events.WORLD, this::onWorld);
    }

    private void onBlockBreak(BlockBreak breakEvent) {
        int x = breakEvent.x();
        int y = breakEvent.y();
        int z = breakEvent.z();
        for (int i = 0; i < used; i++) {
            if (xs[i] == x && ys[i] == y && zs[i] == z) {
                progress[i] = breakEvent.progress();
                touched[i] = clock();
                return;
            }
        }
        if (used == MAX_BLOCKS) {
            drop(0);
        }
        xs[used] = x;
        ys[used] = y;
        zs[used] = z;
        progress[used] = breakEvent.progress();
        touched[used] = clock();
        used++;
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        long now = clock();
        long limit = forget.get() * 50L;
        for (int i = used - 1; i >= 0; i--) {
            if (now - touched[i] > limit) {
                drop(i);
            }
        }
    }

    /** Removes the block at {@code index}, keeping the order of the rest. */
    private void drop(int index) {
        for (int i = index; i < used - 1; i++) {
            xs[i] = xs[i + 1];
            ys[i] = ys[i + 1];
            zs[i] = zs[i + 1];
            progress[i] = progress[i + 1];
            touched[i] = touched[i + 1];
        }
        used--;
    }

    private void onWorld(WorldCanvas canvas) {
        MeteorGame game = meteor();
        if (game == null || game.self() == null) {
            return;
        }
        for (int i = 0; i < used; i++) {
            float at = Math.max(0, Math.min(1, progress[i]));
            int argb = lerp(startColor.get(), endColor.get(), at);
            // Fill fades in as the break goes on; edges stay to mark the block.
            int fill = RenderUtils.withAlpha(argb & 0xFFFFFF, (int) (at * (argb >>> 24)));
            RenderUtils.box(canvas, xs[i], ys[i], zs[i], xs[i] + 1, ys[i] + 1, zs[i] + 1, argb, fill);
        }
    }

    /** A color slid from {@code from} to {@code to}, {@code at} of the way, 0 to 1. */
    private static int lerp(int from, int to, float at) {
        int fromA = from >>> 24;
        int fromR = (from >> 16) & 0xFF;
        int fromG = (from >> 8) & 0xFF;
        int fromB = from & 0xFF;
        int toA = to >>> 24;
        int toR = (to >> 16) & 0xFF;
        int toG = (to >> 8) & 0xFF;
        int toB = to & 0xFF;
        int a = fromA + Math.round((toA - fromA) * at);
        int r = fromR + Math.round((toR - fromR) * at);
        int g = fromG + Math.round((toG - fromG) * at);
        int b = fromB + Math.round((toB - fromB) * at);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /** Milliseconds on the game's forward-only clock. */
    private long clock() {
        MeteorGame game = meteor();
        return game != null ? game.millis() : System.nanoTime() / 1_000_000L;
    }
}
