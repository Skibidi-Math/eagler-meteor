package meteorport.features.antianvil;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.InvUtils;
import meteorport.util.Rotations;

/**
 * Anti Anvil: blocks Auto Anvil drops by placing a block between you and the anvil, Meteor's Anti
 * Anvil.
 *
 * <p>Each tick the port looks up the column above your head: the first cell holding an anvil with
 * a replaceable cell under it gets obsidian placed into that cell, clicked against a solid
 * neighbour, so the anvil lands on obsidian and keeps your helmet intact. The scan climbs as far
 * as the {@code height} setting allows.
 *
 * <p>Known gaps against Meteor 1:1: Meteor's scan is bounded by the game's interaction range and
 * the port uses a setting instead; the anvil spawn can't be intercepted either - cancelling the
 * spawn packet by type name would cancel every entity spawn, so packet-level blocking waits for a
 * typed spawn hook (docs/meteor/PATCHES.md, P-30). No render.
 */
public final class AntiAnvil extends MeteorModule {

    private final IntSetting height = settings()
            .integer("height", "Height", 1, 10, 5)
            .describedAs("How far above you to scan for falling anvils.");
    private final BooleanSetting rotate = settings().bool("rotate", "Rotate", true);

    public AntiAnvil() {
        super(
                "anti-anvil",
                "Anti Anvil",
                "Automatically prevents Auto Anvil by placing between you and the anvil.",
                MeteorCategory.COMBAT);
        tickEveryTick();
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

        int bx = (int) Math.floor(self.x());
        int by = (int) Math.floor(self.y());
        int bz = (int) Math.floor(self.z());
        for (int i = 0; i <= height.get(); i++) {
            int anvilY = by + i + 3;
            if (anvilY >= world.buildHeight()) {
                return;
            }
            if (!"minecraft:anvil".equals(world.block(bx, anvilY, bz).id())) {
                continue;
            }
            int below = anvilY - 1;
            if (!world.block(bx, below, bz).isReplaceable()) {
                continue;
            }
            if (place(self, world, bx, below, bz)) {
                return;
            }
        }
    }

    /** Places obsidian into one cell, clicked against its nearest solid neighbour. */
    private boolean place(SelfView self, WorldView world, int x, int y, int z) {
        int[][] candidates = {{x, y - 1, z}, {x, y, z - 1}, {x, y, z + 1}, {x - 1, y, z}, {x + 1, y, z}};
        String[] faces = {"up", "south", "north", "east", "west"};
        for (int i = 0; i < candidates.length; i++) {
            if (!world.block(candidates[i][0], candidates[i][1], candidates[i][2])
                    .isSolid()) {
                continue;
            }
            if (InvUtils.selectItem(this, self, "minecraft:obsidian") < 0) {
                return false;
            }
            if (rotate.get()) {
                Rotations.Rotation aim = Rotations.to(
                        self.x(),
                        self.eyeY(),
                        self.z(),
                        candidates[i][0] + 0.5,
                        candidates[i][1] + 0.5,
                        candidates[i][2] + 0.5);
                Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_HIGH, 1, false);
            }
            boolean placed = self.useBlock(candidates[i][0], candidates[i][1], candidates[i][2], faces[i], false);
            InvUtils.restore(this, self);
            return placed;
        }
        return false;
    }
}
