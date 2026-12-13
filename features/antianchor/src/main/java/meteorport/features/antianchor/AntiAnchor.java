package meteorport.features.antianchor;

import incari.framework.setting.BooleanSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.InvUtils;
import meteorport.util.Rotations;

/**
 * Anti Anchor: blocks Anchor Aura by putting a slab over your head, Meteor's Anti Anchor.
 *
 * <p>When the port sees a respawn anchor two cells above you with an air cell between (an anchor
 * aura's set-up for the head blast), it places a slab from the hotbar into that middle cell. The
 * slab occupies the cell the anchor's second half would need, so the aura's charge-and-blast
 * sequence around your head fails.
 *
 * <p>Known gaps against Meteor 1:1: Meteor asks the item stack whether it's a slab block; the
 * port matches hotbar ids ending in {@code _slab}, which covers vanilla slabs. The anchor's charge
 * count isn't readable (block-state properties need hook P-29), so the module acts purely on the
 * anchor's position. No render.
 */
public final class AntiAnchor extends MeteorModule {

    private final BooleanSetting rotate = settings().bool("rotate", "Rotate", true);

    public AntiAnchor() {
        super(
                "anti-anchor",
                "Anti Anchor",
                "Automatically prevents Anchor Aura by placing a slab on your head.",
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

        int fx = (int) Math.floor(self.x());
        int fy = (int) Math.floor(self.y());
        int fz = (int) Math.floor(self.z());
        boolean anchorAbove =
                "minecraft:respawn_anchor".equals(world.block(fx, fy + 2, fz).id());
        boolean gapOpen = world.block(fx, fy + 1, fz).isReplaceable();
        if (!anchorAbove || !gapOpen) {
            return;
        }
        if (fy + 1 >= world.buildHeight()) {
            return;
        }

        int slab = slabSlot(self);
        if (slab < 0) {
            return;
        }
        int[][] candidates = {
            {fx, fy, fz}, {fx, fy + 1, fz - 1}, {fx, fy + 1, fz + 1}, {fx - 1, fy + 1, fz}, {fx + 1, fy + 1, fz}
        };
        String[] faces = {"up", "south", "north", "east", "west"};
        for (int i = 0; i < candidates.length; i++) {
            if (!world.block(candidates[i][0], candidates[i][1], candidates[i][2])
                    .isSolid()) {
                continue;
            }
            if (InvUtils.selectItem(this, self, self.slot(slab).itemId()) < 0) {
                return;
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
            self.useBlock(candidates[i][0], candidates[i][1], candidates[i][2], faces[i], false);
            InvUtils.restore(this, self);
            return;
        }
    }

    /** A hotbar slot holding any slab, or -1. */
    private static int slabSlot(SelfView self) {
        for (int i = 0; i < 9; i++) {
            if (self.slot(i).itemId().endsWith("_slab")) {
                return i;
            }
        }
        return -1;
    }
}
