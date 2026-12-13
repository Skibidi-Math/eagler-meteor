package meteorport.features.instantrebreak;

import incari.framework.event.BlockBreak;
import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ColorSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.HitView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.RenderUtils;
import meteorport.util.Rotations;

/**
 * InstantRebreak: instantly re-breaks blocks in the same position.
 *
 * <p>The module remembers the last block you broke (position and face from the break events) and,
 * once the delay allows and that cell holds the same block again, attacks it again without
 * looking at it: the port turns toward the block in the movement packets, sends an interaction
 * against the remembered face, and keeps the block's break going as the cell cycles.
 *
 * <p>Known gaps against Meteor 1:1 (docs/meteor/PATCHES.md, P-41 mining control): Meteor sends the
 * game's own finish-breaking and punch packets, which restart the break server-side in one round
 * trip. The facade has no attack-block action, so the port re-attacks through a use action against
 * the block (harmless against plain blocks) and its swing; the real restart needs the hook. The
 * use is also skipped against anything interactive - blocks with a block entity, doors, gates,
 * buttons, levers and the rest - because a use on those opens or toggles instead of mining. The
 * overlay keeps Meteor's box and colors.
 */
public final class InstantRebreak extends MeteorModule {

    private final IntSetting tickDelay = settings().integer("delay", "Delay (ticks)", 0, 20, 0);
    private final BooleanSetting onlyPick = settings()
            .bool("only-pick", "Only pick", true)
            .describedAs("Only tries to mine the block if you are holding a pickaxe.");
    private final BooleanSetting rotate = settings().bool("rotate", "Rotate", true);
    private final BooleanSetting render = settings().bool("render", "Render", true);
    private final ColorSetting sideColor = settings().color("side-color", "Side color", 0xCC0000);
    private final ColorSetting lineColor = settings().color("line-color", "Line color", 0xCC0000);

    private int blockX;
    private int blockY;
    private int blockZ;
    private String blockName = "";
    private String face = "up";
    private boolean hasTarget;
    private int ticks;

    public InstantRebreak() {
        super(
                "instantrebreak",
                "Instant Rebreak",
                "Instantly re-breaks blocks in the same position.",
                MeteorCategory.PLAYER);
        tickEveryTick();
        on(Events.BLOCK_BREAK, this::onBlockBreak);
        on(Events.WORLD, this::onWorld);
    }

    @Override
    protected void onEnable() {
        hasTarget = false;
        ticks = 0;
    }

    private void onBlockBreak(BlockBreak block) {
        blockX = block.x();
        blockY = block.y();
        blockZ = block.z();
        blockName = block.blockName();
        hasTarget = true;
        HitFace remembered = lastFace;
        face = remembered != null ? remembered.face() : face;
    }

    /** The face of the last crosshair hit is tracked here by the tick handler. */
    private HitFace lastFace;

    private record HitFace(String face) {}

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || self.dead() || world == null) {
            return;
        }

        // Remember the face the crosshair last met, so the re-break uses the same side.
        HitView hit = self.raycast(4.5f);
        if ("block".equals(hit.kind())) {
            lastFace = new HitFace(hit.face());
        }

        if (ticks < tickDelay.get()) {
            ticks++;
            return;
        }
        ticks = 0;

        if (!shouldMine(self, world)) {
            return;
        }
        if (rotate.get()) {
            Rotations.Rotation aim =
                    Rotations.to(self.x(), self.eyeY(), self.z(), blockX + 0.5, blockY + 0.5, blockZ + 0.5);
            Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_MEDIUM, 1, false);
        }
        if (self.useBlock(blockX, blockY, blockZ, face, false)) {
            self.swingHand(false);
        }
    }

    private boolean shouldMine(SelfView self, WorldView world) {
        if (!hasTarget || blockName.isEmpty()) {
            return false;
        }
        var block = world.block(blockX, blockY, blockZ);
        if (block.isAir() || !block.id().equals(blockName)) {
            return false;
        }
        if (isInteractive(block)) {
            return false; // a use on these opens or toggles them instead of mining
        }
        return !onlyPick.get() || self.heldItemId().endsWith("_pickaxe");
    }

    /** Blocks a use click would open or toggle rather than re-break. */
    private static boolean isInteractive(meteorport.game.BlockStateView block) {
        if (!block.blockEntity().isEmpty()) {
            return true; // chests, furnaces, signs, hoppers...
        }
        String id = block.id();
        return id.endsWith("_door")
                || id.endsWith("_trapdoor")
                || id.endsWith("_gate")
                || id.endsWith("_button")
                || id.endsWith("_pressure_plate")
                || id.endsWith("_bed")
                || id.equals("minecraft:lever")
                || id.equals("minecraft:note_block")
                || id.equals("minecraft:jukebox")
                || id.equals("minecraft:cake")
                || id.equals("minecraft:bell")
                || id.equals("minecraft:composter")
                || id.equals("minecraft:flower_pot")
                || id.equals("minecraft:respawn_anchor")
                || id.equals("minecraft:beacon")
                || id.equals("minecraft:daylight_detector");
    }

    private void onWorld(WorldCanvas canvas) {
        if (!render.get() || !hasTarget) {
            return;
        }
        MeteorGame game = meteor();
        if (game == null
                || game.worldView() == null
                || game.self() == null
                || !shouldMine(game.self(), game.worldView())) {
            return;
        }
        RenderUtils.box(
                canvas,
                blockX,
                blockY,
                blockZ,
                blockX + 1,
                blockY + 1,
                blockZ + 1,
                lineColor.get(),
                RenderUtils.withAlpha(sideColor.get(), 10));
    }
}
