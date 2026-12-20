package meteorport.features.infinityminer;

import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.SlotView;
import meteorport.game.WorldView;
import meteorport.util.RenderUtils;
import meteorport.util.Rotations;

/**
 * Infinity Miner: mines forever by switching to repair blocks when the pickaxe runs low.
 *
 * <p>The port watches the held pickaxe's durability. Above the mine threshold it scans the
 * surroundings for the target ore and marks the nearest block; below the repair threshold it
 * switches to the repair ore (mending repairs as the XP orbs come in) and marks that instead.
 * When the inventory is full it can log out.
 *
 * <p>Known gaps against Meteor 1:1: Meteor drives Baritone to path and mine. The port marks the
 * targets and turns, but the continuous destroy packets need the mining-control hook
 * (docs/meteor/PATCHES.md, P-41, Meteor's {@code ClientPlayerInteractionManagerMixin}), and
 * walking home needs pathing the browser port doesn't have; with walk home on and no pathing,
 * the module only logs out. The block lists become a single target ore and repair ore choice.
 */
public final class InfinityMiner extends MeteorModule {

    private enum TargetOre {
        DiamondOre("Diamond", "minecraft:diamond_ore", "minecraft:deepslate_diamond_ore"),
        IronOre("Iron", "minecraft:iron_ore", "minecraft:deepslate_iron_ore"),
        EmeraldOre("Emerald", "minecraft:emerald_ore", "minecraft:deepslate_emerald_ore");

        private final String label;
        private final String first;
        private final String second;

        TargetOre(String label, String first, String second) {
            this.label = label;
            this.first = first;
            this.second = second;
        }
    }

    private final ChoiceSetting<TargetOre> targetOre = settings()
            .choice("target-ore", "Target ore", TargetOre.values(), TargetOre.DiamondOre, value -> value.label);
    private final IntSetting repairThreshold = settings()
            .integer("repair-threshold", "Repair threshold", 1, 99, 20)
            .describedAs("Durability percent at which to start mining the repair ore.");
    private final IntSetting mineThreshold = settings()
            .integer("mine-threshold", "Mine threshold", 1, 99, 70)
            .describedAs("Durability percent at which to go back to the target ore.");
    private final BooleanSetting logOut =
            settings().bool("log-out", "Log out", false).describedAs("Disconnects when the inventory is full.");
    private final IntSetting scanRange = settings().integer("scan-range", "Scan range", 1, 5, 4);

    private boolean repairing;
    private int targetX;
    private int targetY;
    private int targetZ;
    private boolean hasTarget;

    public InfinityMiner() {
        super(
                "infinityminer",
                "Infinity Miner",
                "Mines forever by repairing the pickaxe with mending.",
                MeteorCategory.WORLD);
        tickEveryTick();
        on(Events.WORLD, this::onWorldRender);
    }

    @Override
    protected void onEnable() {
        repairing = false;
        hasTarget = false;
    }

    private void onWorldRender(WorldCanvas canvas) {
        if (!hasTarget) {
            return;
        }
        RenderUtils.box(
                canvas,
                targetX,
                targetY,
                targetZ,
                targetX + 1,
                targetY + 1,
                targetZ + 1,
                RenderUtils.withAlpha(0x3333CC, 50),
                RenderUtils.withAlpha(0x3333CC, 255));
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

        SlotView held = self.slot(self.selectedSlot());
        boolean isPickaxe = held.itemId().endsWith("_pickaxe");
        int percent = held.maxDurability() > 0 && isPickaxe ? held.durabilityLeft() * 100 / held.maxDurability() : 100;

        if (isPickaxe) {
            if (repairing && percent >= mineThreshold.get()) {
                repairing = false;
            } else if (!repairing && percent <= repairThreshold.get()) {
                repairing = true;
            }
        }

        if (logOut.get() && inventoryFull(self)) {
            game.disconnect("Infinity Miner: inventory full.");
            return;
        }

        TargetOre ore = targetOre.get();
        scan(world, self, repairing ? "minecraft:coal_ore" : ore.first, repairing ? "minecraft:coal_ore" : ore.second);
        if (hasTarget) {
            Rotations.Rotation aim =
                    Rotations.to(self.x(), self.eyeY(), self.z(), targetX + 0.5, targetY + 0.5, targetZ + 0.5);
            Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_HIGH, 2, false);
            self.swingHand(false);
        }
    }

    private void scan(WorldView world, SelfView self, String wantedA, String wantedB) {
        hasTarget = false;
        int px = (int) Math.floor(self.x());
        int py = (int) Math.floor(self.y());
        int pz = (int) Math.floor(self.z());
        double best = Double.MAX_VALUE;
        int range = scanRange.get();
        for (int dy = range; dy >= -range; dy--) {
            for (int dx = -range; dx <= range; dx++) {
                for (int dz = -range; dz <= range; dz++) {
                    int x = px + dx;
                    int y = py + dy;
                    int z = pz + dz;
                    String id = world.block(x, y, z).id();
                    if (!id.equals(wantedA) && !id.equals(wantedB)) {
                        continue;
                    }
                    double d = (dx * dx + dy * dy + dz * dz);
                    if (d < best) {
                        best = d;
                        targetX = x;
                        targetY = y;
                        targetZ = z;
                        hasTarget = true;
                    }
                }
            }
        }
    }

    private boolean inventoryFull(SelfView self) {
        for (int i = 0; i < 36; i++) {
            if (self.slot(i).empty()) {
                return false;
            }
        }
        return true;
    }
}
