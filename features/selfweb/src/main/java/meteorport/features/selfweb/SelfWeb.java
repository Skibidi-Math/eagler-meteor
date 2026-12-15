package meteorport.features.selfweb;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.EntityUtils;
import meteorport.util.InvUtils;
import meteorport.util.Rotations;

/**
 * Self Web: places a cobweb in your own feet cell so you slow to a crawl, Meteor's Self Web.
 *
 * <p>Normal mode webs your feet cell the tick you enable the module (and, with {@code
 * double-place}, the cell above too); Smart mode holds off until a player walks inside the range,
 * then webs. The web is clicked against the nearest solid neighbour of the cell, with the rotation
 * queued server-side, and {@code auto-toggle} turns the module off after the web lands.
 *
 * <p>Known gaps against Meteor 1:1: Meteor clicks the web straight into your own hitbox cell
 * without a support block (its BlockUtils places via the packet path); the port needs a solid
 * neighbour to click against, so webs floating in air with nothing adjacent need the packet-place
 * hook (docs/meteor/PATCHES.md, P-26). No render.
 */
public final class SelfWeb extends MeteorModule {

    private enum Mode {
        /** Web on toggle. */
        Normal,
        /** Web only while a player is near. */
        Smart
    }

    private static final String WEB = "minecraft:cobweb";

    private final ChoiceSetting<Mode> mode = settings()
            .choice("mode", "Mode", Mode.values(), Mode.Normal, value -> switch (value) {
                case Normal -> "Normal";
                case Smart -> "Smart";
            });
    private final IntSetting range =
            settings().integer("range", "Range", 1, 7, 3).describedAs("How close a player must be, in Smart mode.");
    private final BooleanSetting doubles =
            settings().bool("double-place", "Double place", false).describedAs("Also webs the cell above your feet.");
    private final BooleanSetting turnOff = settings().bool("auto-toggle", "Auto toggle", true);
    private final BooleanSetting rotate = settings().bool("rotate", "Rotate", true);

    private boolean done;

    public SelfWeb() {
        super("self-web", "Self Web", "Automatically places webs on you.", MeteorCategory.COMBAT);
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
        if (mode.get() == Mode.Smart && !playerNear(game)) {
            return;
        }

        int fx = (int) Math.floor(self.x());
        int fy = (int) Math.floor(self.y());
        int fz = (int) Math.floor(self.z());
        boolean placed = place(self, world, fx, fy, fz);
        if (placed && doubles.get()) {
            place(self, world, fx, fy + 1, fz);
        }
        if (placed) {
            done = true;
        }
    }

    private boolean playerNear(MeteorGame game) {
        return !EntityUtils.targets(game, range.get(), e -> EntityUtils.combatTarget(e, true, false, false, false))
                .isEmpty();
    }

    /** Webs one cell, clicked against its nearest solid neighbour. */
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
            if (InvUtils.selectItem(this, self, WEB) < 0) {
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
