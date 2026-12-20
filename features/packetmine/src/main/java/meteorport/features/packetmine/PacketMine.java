package meteorport.features.packetmine;

import incari.framework.event.ClickListener;
import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.HitView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.RenderUtils;
import meteorport.util.Rotations;
import meteorport.util.Utils;

/**
 * Packet Mine: mines blocks without the mining animation.
 *
 * <p>The port keeps a standing target: the block you left-click (Meteor mines what you attack,
 * so the target is acquired on the attack press through {@code self().raycast}). It
 * holds the position until the block is gone or you walk out of range, turns to it with a
 * PRIORITY_HIGH rotation, and draws the box (red while working). The block list Meteor filters
 * by becomes the raycast target itself: you aim at what you want gone.
 *
 * <p>Known gaps against Meteor 1:1: the packets. Meteor sends the start/stop destroy sequence
 * itself (with optional abort spam to hide the progress) and switches to the best tool when the
 * block is ready; those need the mining-control hook (docs/meteor/PATCHES.md, P-41, Meteor's
 * {@code ClientPlayerInteractionManagerMixin} via {@code startPrediction}). Until it lands the
 * module selects the target, aims, and can pick the tool family from the hotbar; break it by
 * hand or wait for the hook.
 */
public final class PacketMine extends MeteorModule {

    private static final String[] SHOVEL_IDS = {
        "minecraft:dirt",
        "minecraft:grass_block",
        "minecraft:sand",
        "minecraft:gravel",
        "minecraft:snow",
        "minecraft:soul_sand",
        "minecraft:coarse_dirt"
    };

    private final IntSetting delay = settings()
            .integer("delay", "Delay (ticks)", 0, 20, 1)
            .describedAs("Ticks between re-targets once the current one is gone.");
    private final BooleanSetting rotate =
            settings().bool("rotate", "Rotate", true).describedAs("Sends the rotation toward the mined block.");
    private final BooleanSetting autoSwitch = settings()
            .bool("auto-switch", "Auto switch", false)
            .describedAs(
                    "Selects a matching tool family from the hotbar for the target; break progress itself needs P-41.");

    private int targetX;
    private int targetY;
    private int targetZ;
    private boolean hasTarget;
    private boolean acquire;
    private int timer;

    public PacketMine() {
        super("packetmine", "Packet Mine", "Sends packets to mine blocks without the animation.", MeteorCategory.WORLD);
        tickEveryTick();
        on(Events.WORLD, this::onWorldRender);
        on(Events.CLICK, (ClickListener) button -> {
            if (button == ClickListener.LEFT) {
                acquire = true; // Meteor mines the block you left-click
            }
        });
    }

    @Override
    protected void onEnable() {
        hasTarget = false;
        timer = 0;
    }

    private void onWorldRender(WorldCanvas canvas) {
        if (hasTarget) {
            RenderUtils.box(
                    canvas,
                    targetX,
                    targetY,
                    targetZ,
                    targetX + 1,
                    targetY + 1,
                    targetZ + 1,
                    RenderUtils.withAlpha(0xCC0000, 30),
                    RenderUtils.withAlpha(0xCC0000, 255));
        }
    }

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

        if (hasTarget) {
            if (world.block(targetX, targetY, targetZ).isAir()) {
                hasTarget = false;
                timer = delay.get();
            } else if (Utils.distanceSquared(self.x(), self.y(), self.z(), targetX + 0.5, targetY + 0.5, targetZ + 0.5)
                    > 36.0) {
                hasTarget = false;
            }
        }

        if (!hasTarget) {
            if (timer > 0) {
                timer--;
                return;
            }
            if (!acquire) {
                return; // only a left-click picks the target
            }
            acquire = false;
            HitView hit = self.raycast(5.5);
            if ("block".equals(hit.kind())
                    && !world.block(hit.blockX(), hit.blockY(), hit.blockZ()).isAir()) {
                targetX = hit.blockX();
                targetY = hit.blockY();
                targetZ = hit.blockZ();
                hasTarget = true;
                if (autoSwitch.get()) {
                    selectTool(self, targetX, targetY, targetZ, world);
                }
            } else {
                return;
            }
        }

        if (rotate.get()) {
            Rotations.Rotation aim =
                    Rotations.to(self.x(), self.eyeY(), self.z(), targetX + 0.5, targetY + 0.5, targetZ + 0.5);
            Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_HIGH, 2, false);
        }
    }

    /** Picks the hotbar slot whose tool family suits the target block, Meteor's auto-switch spirit. */
    private void selectTool(SelfView self, int x, int y, int z, WorldView world) {
        String id = world.block(x, y, z).id();
        String suffix;
        if (isShovelly(id)) {
            suffix = "_shovel";
        } else if (id.endsWith("_log") || id.endsWith("_planks") || id.contains("wood")) {
            suffix = "_axe";
        } else {
            suffix = "_pickaxe";
        }
        for (int i = 0; i < 9; i++) {
            if (self.slot(i).itemId().endsWith(suffix)) {
                self.setSelectedSlot(i);
                return;
            }
        }
    }

    private boolean isShovelly(String id) {
        for (String wanted : SHOVEL_IDS) {
            if (id.equals(wanted)) {
                return true;
            }
        }
        return false;
    }
}
