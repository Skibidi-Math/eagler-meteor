package meteorport.features.holehud;

import incari.framework.hud.Anchor;
import incari.framework.hud.HudCanvas;
import incari.framework.hud.TextElement;
import incari.framework.hud.Tone;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.BlockStateView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import org.jspecify.annotations.Nullable;

/**
 * Hole HUD: tells you how safe the hole you're standing in is.
 *
 * <p>The module reads the 3x3 cells around your feet each tick: how many of the eight ring
 * cells are open decides the size (a sealed ring is 1x1, up to two openings 2x1, five 2x2,
 * more is open ground), and whether every wall is blast-proof (obsidian, bedrock, crying
 * obsidian, netherite block) decides safe versus unsafe, Meteor's hole classification. The
 * text is rebuilt only when the verdict changes.
 */
public final class HoleHUD extends MeteorModule {

    private static final String[] SAFE_BLOCKS = {
            "minecraft:obsidian", "minecraft:bedrock", "minecraft:crying_obsidian", "minecraft:netherite_block"
    };

    private int sizeOpenings = -1;
    private boolean allSafe;
    private String lastText = "";

    public HoleHUD() {
        super("holehud", "Hole HUD", "Describes the hole you stand in.", MeteorCategory.HUD);
        tickEveryTick();
        hud(new VerdictLine());
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            sizeOpenings = -1;
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || self.dead() || world == null) {
            sizeOpenings = -1;
            return;
        }

        int x = (int) Math.floor(self.x());
        int y = (int) Math.floor(self.y());
        int z = (int) Math.floor(self.z());
        int openings = 0;
        boolean safe = true;
        for (int dy = 0; dy <= 1 && safe; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    BlockStateView cell = world.block(x + dx, y + dy, z + dz);
                    boolean closed = cell.isSolid() && cell.isFullCube();
                    if (!closed) {
                        openings++;
                    } else if (dy == 0 && !isSafeBlock(cell.id())) {
                        safe = false;
                    }
                }
            }
        }
        sizeOpenings = openings;
        allSafe = safe;
    }

    private static boolean isSafeBlock(String id) {
        for (String candidate : SAFE_BLOCKS) {
            if (candidate.equals(id)) {
                return true;
            }
        }
        return false;
    }

    private static String sizeLabel(int openings) {
        if (openings == 0) {
            return "1x1";
        }
        if (openings <= 2) {
            return "2x1";
        }
        if (openings <= 5) {
            return "2x2";
        }
        return "open";
    }

    private final class VerdictLine extends TextElement {

        private VerdictLine() {
            super("verdict", "Hole HUD", Anchor.TOP_LEFT, 2, 2);
        }

        @Override
        protected @Nullable String text(HudCanvas canvas) {
            if (canvas.editing() && sizeOpenings < 0) {
                return "1x1 safe";
            }
            if (sizeOpenings < 0) {
                return null;
            }
            String next = sizeLabel(sizeOpenings) + (allSafe ? " safe" : " unsafe");
            if (!next.equals(lastText)) {
                lastText = next;
            }
            return lastText;
        }

        @Override
        protected @Nullable String widest() {
            return "2x2 unsafe";
        }

        @Override
        protected Tone tone() {
            if (sizeOpenings < 0) {
                return Tone.MUTED;
            }
            return allSafe ? Tone.POSITIVE : Tone.WARNING;
        }
    }
}
