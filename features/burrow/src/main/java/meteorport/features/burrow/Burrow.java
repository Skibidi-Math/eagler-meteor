package meteorport.features.burrow;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.InvUtils;
import meteorport.util.Rotations;

/**
 * Burrow: clips a block into the cell you stand in, Meteor's Burrow.
 *
 * <p>The port checks that your feet cell is still replaceable and your head has room, jumps, and
 * the tick your feet rise past the trigger height it swaps to the chosen block (ender chest,
 * obsidian family, an anvil, or whatever you hold), rotates onto the block below your cell, and
 * clicks it so the block lands in the cell you're leaving. You settle back down into the block -
 * burrowed.
 *
 * <p>Known gaps against Meteor 1:1: instant mode's rubber-band - four fabricated move packets
 * above your position plus a teleport - needs the packet-place/position hook (docs/meteor/
 * PATCHES.md, P-26), so Instant jumps the visible way and skips the packet lift; the Timer
 * module's speed override isn't referenced (no cross-module hook), and the packet-place sequence
 * Meteor uses for the click is replaced by the facade's useBlock.
 */
public final class Burrow extends MeteorModule {

    private enum BlockChoice {
        /** An ender chest, which the target can still break. */
        EChest,
        /** Obsidian or crying obsidian. */
        Obsidian,
        /** An anvil, which drops on you. */
        Anvil,
        /** Whatever the player holds. */
        Held
    }

    private final ChoiceSetting<BlockChoice> block = settings()
            .choice("block-to-use", "Block", BlockChoice.values(), BlockChoice.EChest, value -> switch (value) {
                case EChest -> "EChest";
                case Obsidian -> "Obsidian";
                case Anvil -> "Anvil";
                case Held -> "Held";
            });
    private final BooleanSetting automatic = settings()
            .bool("automatic", "Automatic", true)
            .describedAs("Jumps by itself instead of waiting for the player's jump.");
    private final BooleanSetting instant = settings()
            .bool("instant", "Instant", false)
            .describedAs("Lifts you with packets instead of a jump (needs P-26; jumps meanwhile).");
    private final BooleanSetting center = settings().bool("center", "Center", true);
    private final BooleanSetting onlyInHole = settings().bool("only-in-holes", "Only in hole", false);
    private final BooleanSetting rotate = settings().bool("rotate", "Rotate", true);
    private final FloatSetting triggerHeight =
            settings().decimal("trigger-height", "Trigger height", 0.1f, 2, 0.1f, 1.12f);

    private int feetY;
    private boolean jumped;

    public Burrow() {
        super("burrow", "Burrow", "Attempts to clip you into a block.", MeteorCategory.COMBAT);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        MeteorGame game = meteor();
        SelfView self = game == null ? null : game.self();
        WorldView world = game == null ? null : game.worldView();
        if (self == null || world == null) {
            setEnabled(false);
            return;
        }
        if (!world.block((int) Math.floor(self.x()), (int) Math.floor(self.y()), (int) Math.floor(self.z()))
                .isReplaceable()) {
            error("Already burrowed, disabling.");
            setEnabled(false);
            return;
        }
        if (onlyInHole.get() && !inHole(world, self)) {
            error("Not in a hole, disabling.");
            setEnabled(false);
            return;
        }
        if (!headroom(world, self)) {
            error("Not enough headroom to burrow, disabling.");
            setEnabled(false);
            return;
        }
        if (findBlock(self) < 0) {
            error("No burrow block found, disabling.");
            setEnabled(false);
            return;
        }
        feetY = (int) Math.floor(self.y());
        jumped = false;
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || world == null || self.dead()) {
            return;
        }
        if (automatic.get() && !jumped) {
            self.jump();
            jumped = true;
        }
        // Instant mode fires as soon as you clear the cell; otherwise the full trigger height.
        if (self.y() > feetY + (instant.get() ? 0.1 : triggerHeight.get())) {
            burrow(self, world);
            setEnabled(false);
        }
    }

    /** Swaps to the block and clicks it into the cell you're rising out of. */
    private void burrow(SelfView self, WorldView world) {
        int bx = (int) Math.floor(self.x());
        int bz = (int) Math.floor(self.z());
        if (center.get()) {
            self.setVel((bx + 0.5 - self.x()) * 0.3, self.velY(), (bz + 0.5 - self.z()) * 0.3);
        }
        if (!world.block(bx, feetY, bz).isReplaceable()) {
            return;
        }
        int[] support = {bx, feetY - 1, bz, 0};
        if (!world.block(support[0], support[1], support[2]).isSolid()) {
            return;
        }
        if (findBlock(self) < 0) {
            return;
        }
        if (rotate.get()) {
            Rotations.Rotation aim =
                    Rotations.to(self.x(), self.eyeY(), self.z(), support[0] + 0.5, support[1] + 0.5, support[2] + 0.5);
            Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_HIGH, 1, false);
        }
        self.useBlock(support[0], support[1], support[2], "up", false);
        // The rubber-band back down into the block is P-26; gravity does it for now.
    }

    /** The hotbar slot of the chosen burrow block, or -1. */
    private int findBlock(SelfView self) {
        return switch (block.get()) {
            case EChest -> InvUtils.findHotbar(self, "minecraft:ender_chest");
            case Obsidian ->
                InvUtils.findHotbar(self, "minecraft:obsidian") >= 0
                        ? InvUtils.findHotbar(self, "minecraft:obsidian")
                        : InvUtils.findHotbar(self, "minecraft:crying_obsidian");
            case Anvil -> findSuffix(self, "_anvil");
            case Held -> self.selectedSlot();
        };
    }

    private static int findSuffix(SelfView self, String suffix) {
        for (int i = 0; i < 9; i++) {
            if (self.slot(i).itemId().endsWith(suffix)) {
                return i;
            }
        }
        return -1;
    }

    /** The four side walls of your feet cell are blast resistant. */
    private static boolean inHole(WorldView world, SelfView self) {
        int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        int x = (int) Math.floor(self.x());
        int y = (int) Math.floor(self.y());
        int z = (int) Math.floor(self.z());
        for (int[] side : sides) {
            meteorport.game.BlockStateView wall = world.block(x + side[0], y, z + side[1]);
            if (!wall.isSolid() || (wall.hardness() >= 0 && wall.hardness() < 50)) {
                return false;
            }
        }
        return true;
    }

    /** The four corners above your head must be clear, Meteor's checkHead. */
    private static boolean headroom(WorldView world, SelfView self) {
        double x = self.x();
        double y = self.y() + 2.3;
        double z = self.z();
        for (double[] corner :
                new double[][] {{x + .3, z + .3}, {x + .3, z - .3}, {x - .3, z - .3}, {x - .3, z + .3}}) {
            if (!world.block(corner[0], y, corner[1]).isReplaceable()) {
                return false;
            }
        }
        return true;
    }
}
