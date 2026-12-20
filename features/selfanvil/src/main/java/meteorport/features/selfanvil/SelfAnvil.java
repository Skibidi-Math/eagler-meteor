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
 * Self Anvil: drops an anvil on your own head so nobody can jump into your hole, Meteor's Self
 * Anvil.
 *
 * <p>Each tick the module looks two blocks above your feet: empty, it clicks an anvil from your
 * hotbar against the nearest solid neighbour, with the rotation queued server-side, and the
 * module switches itself off the tick the anvil lands.
 *
 * <p>Known gaps against Meteor 1:1: Meteor clicks the anvil straight into the cell above you
 * without a support block (its BlockUtils places via the packet path); the port needs a solid
 * neighbour to click against, so holes with nothing adjacent to the cell need the packet-place
 * hook (docs/meteor/PATCHES.md, P-26). Meteor also cancels the anvil screen the moment it opens;
 * the framework has no screen-open event yet (the screen accessors of P-27 don't fire one), so
 * the anvil UI still shows when you click through the placed anvil.
 */
public final class SelfAnvil extends MeteorModule {

    private static final String[] ANVILS = {"minecraft:anvil", "minecraft:chipped_anvil", "minecraft:damaged_anvil"};

    private final BooleanSetting rotate = settings().bool("rotate", "Rotate", true);
    private final BooleanSetting turnOff =
            settings().bool("auto-toggle", "Auto toggle", true).describedAs("Switch off once the anvil lands.");

    private boolean done;

    public SelfAnvil() {
        super(
                "self-anvil",
                "Self Anvil",
                "Automatically places an anvil on you to prevent other players from going into your hole.",
                MeteorCategory.COMBAT);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        done = false;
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
        if (done) {
            if (turnOff.get()) {
                setEnabled(false);
            }
            return;
        }

        int fx = (int) Math.floor(self.x());
        int fy = (int) Math.floor(self.y());
        int fz = (int) Math.floor(self.z());
        int x = fx;
        int y = fy + 2;
        int z = fz;

        String there = world.block(x, y, z).id();
        if (there.endsWith("_anvil")) {
            // The anvil is already where it belongs; Meteor's module has nothing left to do.
            done = true;
            return;
        }
        if (!world.block(x, y, z).isReplaceable() || y >= world.buildHeight()) {
            return;
        }
        if (place(self, world, x, y, z)) {
            done = true;
        }
    }

    /** Places an anvil in the cell, clicked against its nearest solid neighbour. */
    private boolean place(SelfView self, WorldView world, int x, int y, int z) {
        String anvilId = null;
        for (String id : ANVILS) {
            if (InvUtils.findHotbar(self, id) >= 0) {
                anvilId = id;
                break;
            }
        }
        if (anvilId == null) {
            return false;
        }

        int[][] candidates = {{x, y - 1, z}, {x, y, z - 1}, {x, y, z + 1}, {x - 1, y, z}, {x + 1, y, z}};
        String[] faces = {"up", "south", "north", "east", "west"};
        for (int i = 0; i < candidates.length; i++) {
            if (!world.block(candidates[i][0], candidates[i][1], candidates[i][2])
                    .isSolid()) {
                continue;
            }
            int saved = InvUtils.selectItem(this, self, anvilId);
            if (saved < 0) {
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
