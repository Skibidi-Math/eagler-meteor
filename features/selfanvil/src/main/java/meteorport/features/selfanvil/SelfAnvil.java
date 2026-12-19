package meteorport.features.selfanvil;

import incari.framework.setting.BooleanSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.InvUtils;
import meteorport.util.Rotations;

/**
 * Self Anvil: places an anvil above your head so nobody can drop into your hole, Meteor's Self
 * Anvil.
 *
 * <p>On enable it clicks an anvil from your hotbar into the cell above your head, against the
 * nearest solid neighbour of that cell with the rotation queued server-side, and turns itself off
 * once the anvil lands.
 *
 * <p>Known gaps against Meteor 1:1: Meteor also cancels the anvil screen opening, which needs a
 * screen-open event the framework doesn't have yet; only the plain anvil is matched, not the
 * chipped and damaged variants; and Meteor places through the packet path without a support
 * block, while the port needs a solid neighbour to click against (docs/meteor/PATCHES.md, P-26).
 */
public final class SelfAnvil extends MeteorModule {

    private static final String ANVIL = "minecraft:anvil";

    private final BooleanSetting rotate = settings().bool("rotate", "Rotate", true);

    public SelfAnvil() {
        super(
                "self-anvil",
                "Self Anvil",
                "Automatically places an anvil on you to prevent other players from going into your hole.",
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

        if (place(self, world, fx, fy + 2, fz)) {
            setEnabled(false);
        }
    }

    /** Places the anvil one cell, clicked against its nearest solid neighbour. */
    private boolean place(SelfView self, WorldView world, int x, int y, int z) {
        if (!world.block(x, y, z).isReplaceable() || y >= world.buildHeight()) {
            return false;
        }
        int[][] candidates = {{x, y - 1, z}, {x, y, z - 1}, {x, y, z + 1}, {x - 1, y, z}, {x + 1, y, z}};
        String[] faces = {"up", "south", "north", "east", "west"};
        for (int i = 0; i < candidates.length; i++) {
            if (!world.block(candidates[i][0], candidates[i][1], candidates[i][2])
                    .isSolid()) {
                continue;
            }
            if (InvUtils.selectItem(this, self, ANVIL) < 0) {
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
                Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_MEDIUM, 1, false);
            }
            boolean placed = self.useBlock(candidates[i][0], candidates[i][1], candidates[i][2], faces[i], false);
            InvUtils.restore(this, self);
            return placed;
        }
        return false;
    }
}
