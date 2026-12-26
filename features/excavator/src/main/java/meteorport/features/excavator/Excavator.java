package meteorport.features.excavator;

import incari.framework.event.ClickListener;
import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.BooleanSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.HitView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.BlockMiner;
import meteorport.util.RenderUtils;
import meteorport.util.Rotations;

/**
 * Excavator: clears a selection you draw in the world.
 *
 * <p>Right-click a first corner with the crosshair on a block, right-click a second one, and the
 * module walks the box: every tick it picks the next breakable block inside (top down, nearest
 * first), queues a PRIORITY_HIGH rotation to it, swings and breaks it, with the selection and the current
 * target drawn on the world canvas. When the box is empty the module stops or, with keep active,
 * resets to drawing the next selection.
 *
 * <p>Known gaps against Meteor 1:1: Meteor hands the selection to Baritone, which also walks to
 * the blocks. The port breaks what's in reach and doesn't move you. Selection comes from the
 * crosshair raycast instead of Baritone's renderer.
 */
public final class Excavator extends MeteorModule {

    private enum Status {
        /** Waiting for the first corner. */
        SelectStart,
        /** Waiting for the second corner. */
        SelectEnd,
        /** Digging the selection. */
        Working
    }

    private final BooleanSetting keepActive = settings()
            .bool("keep-active", "Keep active", false)
            .describedAs("After the excavation, waits for the next selection instead of turning off.");
    private final BooleanSetting logSelection =
            settings().bool("log-selection", "Log selection", true).describedAs("Announces each corner as it's set.");

    private Status status = Status.SelectStart;
    private int minX;
    private int minY;
    private int minZ;
    private int maxX;
    private int maxY;
    private int maxZ;
    private int targetX;
    private int targetY;
    private int targetZ;
    private boolean hasTarget;
    private final BlockMiner miner = new BlockMiner();

    public Excavator() {
        super("excavator", "Excavator", "Clears a selection of blocks.", MeteorCategory.WORLD);
        on(Events.CLICK, (ClickListener) this::onClick);
        tickEveryTick();
        on(Events.WORLD, this::onWorldRender);
    }

    @Override
    protected void onEnable() {
        status = Status.SelectStart;
        hasTarget = false;
        miner.reset();
        info("Right-click the first corner of the excavation.");
    }

    @Override
    protected void onDisable() {
        status = Status.SelectStart;
        hasTarget = false;
    }

    private void onClick(int button) {
        MeteorGame game = meteor();
        SelfView self = game == null ? null : game.self();
        if (button != ClickListener.RIGHT || self == null) {
            return;
        }
        HitView hit = self.raycast(5);
        if (!"block".equals(hit.kind())) {
            return;
        }
        if (status == Status.SelectStart) {
            minX = hit.blockX();
            minY = hit.blockY();
            minZ = hit.blockZ();
            maxX = minX;
            maxY = minY;
            maxZ = minZ;
            status = Status.SelectEnd;
            if (logSelection.get()) {
                info("Start corner: " + minX + ", " + minY + ", " + minZ);
            }
        } else if (status == Status.SelectEnd) {
            maxX = hit.blockX();
            maxY = hit.blockY();
            maxZ = hit.blockZ();
            minX = Math.min(minX, maxX);
            minY = Math.min(minY, maxY);
            minZ = Math.min(minZ, maxZ);
            maxX = Math.max(minX, maxX);
            maxY = Math.max(minY, maxY);
            maxZ = Math.max(minZ, maxZ);
            status = Status.Working;
            if (logSelection.get()) {
                info("End corner: " + hit.blockX() + ", " + hit.blockY() + ", " + hit.blockZ() + "; digging.");
            }
        }
    }

    private void onWorldRender(WorldCanvas canvas) {
        if (status != Status.Working) {
            return;
        }
        RenderUtils.box(
                canvas,
                minX,
                minY,
                minZ,
                maxX + 1,
                maxY + 1,
                maxZ + 1,
                RenderUtils.withAlpha(0xFFFFFF, 50),
                RenderUtils.withAlpha(0xFFFFFF, 255));
        if (hasTarget) {
            RenderUtils.box(
                    canvas,
                    targetX,
                    targetY,
                    targetZ,
                    targetX + 1,
                    targetY + 1,
                    targetZ + 1,
                    RenderUtils.withAlpha(0xCC0000, 50),
                    RenderUtils.withAlpha(0xCC0000, 255));
        }
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null || status != Status.Working) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || self.dead() || world == null) {
            return;
        }

        miner.tick(world);
        hasTarget = false;
        for (int y = maxY; y >= minY && !hasTarget; y--) {
            for (int x = minX; x <= maxX && !hasTarget; x++) {
                for (int z = minZ; z <= maxZ && !hasTarget; z++) {
                    var block = world.block(x, y, z);
                    if (block.isAir() || block.isLiquid() || block.hardness() < 0) {
                        continue;
                    }
                    // The same eye-to-block-box reach the miner sends against: a block the scan
                    // picks but the miner refuses (a pit's far wall below the rim, say) would be
                    // re-picked every tick and stall the dig.
                    if (!BlockMiner.reachable(self, x, y, z)) {
                        continue;
                    }
                    targetX = x;
                    targetY = y;
                    targetZ = z;
                    hasTarget = true;
                }
            }
        }

        if (!hasTarget) {
            if (keepActive.get()) {
                status = Status.SelectStart;
                info("Selection cleared; right-click the next first corner.");
            } else {
                setEnabled(false);
            }
            return;
        }

        Rotations.Rotation aim =
                Rotations.to(self.x(), self.eyeY(), self.z(), targetX + 0.5, targetY + 0.5, targetZ + 0.5);
        Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_HIGH, 2, false);
        if (miner.mine(game, self, world.block(targetX, targetY, targetZ), targetX, targetY, targetZ)) {
            self.swingHand(false);
        }
    }
}
