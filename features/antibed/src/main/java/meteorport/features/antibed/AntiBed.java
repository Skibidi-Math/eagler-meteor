package meteorport.features.antibed;

import incari.framework.setting.BooleanSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.BlockStateView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.InvUtils;
import meteorport.util.Rotations;

/**
 * Anti Bed: stops bed bombing by filling your own cells with string, Meteor's Anti Bed.
 *
 * <p>While you sit in a hole, the port fills the cells you pick - above your head (top), in your
 * upper hitbox (middle, the default), or at your feet (bottom) - with string from the hotbar. A
 * cell holding string can't hold a bed, so AnchorAura-style bed placements around you fail.
 *
 * <p>Known gaps against Meteor 1:1: the "break the bed that did appear above your head" step
 * needs the block-attack packet hook (docs/meteor/PATCHES.md, P-27) and is guarded off; the
 * hole check approximates Meteor's with the blast-resistant walls of your feet cell (hardness
 * stands in for resistance, P-29); no render.
 */
public final class AntiBed extends MeteorModule {

    private final BooleanSetting placeStringTop = settings()
            .bool("place-string-top", "Place string top", false)
            .describedAs("Fills the cell above your head.");
    private final BooleanSetting placeStringMiddle = settings()
            .bool("place-string-middle", "Place string middle", true)
            .describedAs("Fills your upper hitbox cell.");
    private final BooleanSetting placeStringBottom =
            settings().bool("place-string-bottom", "Place string bottom", false).describedAs("Fills your feet cell.");
    private final BooleanSetting onlyInHole = settings().bool("only-in-hole", "Only in hole", true);

    public AntiBed() {
        super("anti-bed", "Anti Bed", "Places string to prevent beds being placed on you.", MeteorCategory.COMBAT);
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
        int fx = (int) Math.floor(self.x());
        int fy = (int) Math.floor(self.y());
        int fz = (int) Math.floor(self.z());
        if (onlyInHole.get() && !inHole(world, fx, fy, fz)) {
            return;
        }

        // Breaking a bed that already appeared above the head needs P-27 (block-attack packets).
        if (world.block(fx, fy + 1, fz).id().endsWith("_bed")) {
            Rotations.Rotation aim = Rotations.to(self.x(), self.eyeY(), self.z(), fx + 0.5, fy + 1.5, fz + 0.5);
            Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_HIGH, 1, false);
        }

        if (placeStringTop.get()) {
            place(self, world, fx, fy + 2, fz);
        }
        if (placeStringMiddle.get()) {
            place(self, world, fx, fy + 1, fz);
        }
        if (placeStringBottom.get()) {
            place(self, world, fx, fy, fz);
        }
    }

    /** Strings one cell, clicked against its nearest solid neighbour. */
    private void place(SelfView self, WorldView world, int x, int y, int z) {
        BlockStateView cell = world.block(x, y, z);
        if (!cell.isReplaceable() || "minecraft:string".equals(cell.id()) || y >= world.buildHeight()) {
            return;
        }
        int[][] candidates = {{x, y - 1, z}, {x, y, z - 1}, {x, y, z + 1}, {x - 1, y, z}, {x + 1, y, z}};
        String[] faces = {"up", "south", "north", "east", "west"};
        for (int i = 0; i < candidates.length; i++) {
            if (!world.block(candidates[i][0], candidates[i][1], candidates[i][2])
                    .isSolid()) {
                continue;
            }
            if (InvUtils.selectItem(this, self, "minecraft:string") < 0) {
                return;
            }
            Rotations.Rotation aim = Rotations.to(
                    self.x(),
                    self.eyeY(),
                    self.z(),
                    candidates[i][0] + 0.5,
                    candidates[i][1] + 0.5,
                    candidates[i][2] + 0.5);
            Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_HIGH, 1, false);
            self.useBlock(candidates[i][0], candidates[i][1], candidates[i][2], faces[i], false);
            InvUtils.restore(this, self);
            return;
        }
    }

    /** Meteor's hole check, with hardness standing in for blast resistance (P-29). */
    private static boolean inHole(WorldView world, int x, int y, int z) {
        int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] side : sides) {
            BlockStateView wall = world.block(x + side[0], y, z + side[1]);
            if (wall.hardness() >= 0 && wall.hardness() < 50) {
                return false;
            }
        }
        return true;
    }
}
