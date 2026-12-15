package meteorport.features.autoweb;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.FloatSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.EntityUtils;
import meteorport.util.InvUtils;
import meteorport.util.Rotations;
import meteorport.util.Utils;

/**
 * Auto Web: traps another player in cobwebs, Meteor's Auto Web.
 *
 * <p>The port picks the nearest player in range (with movement prediction, like Meteor's), and
 * places cobwebs from the hotbar into their feet cell - and, with {@code doubles}, the cell above
 * too - clicked against a solid neighbour, with the rotation queued server-side. Cells out of
 * place range or hidden behind walls beyond the walls range are skipped.
 *
 * <p>Known gaps against Meteor 1:1: no render overlay, target priority is nearest-only, and the
 * owner/vehicle checks Meteor layers on top are dropped. Webs with no adjacent solid block need
 * the packet-place hook (docs/meteor/PATCHES.md, P-26).
 */
public final class AutoWeb extends MeteorModule {

    private static final String WEB = "minecraft:cobweb";

    private final FloatSetting targetRange = settings().decimal("target-range", "Target range", 0, 10, 0.1f, 3);
    private final FloatSetting placeRange = settings().decimal("place-range", "Place range", 0, 6, 0.1f, 4);
    private final FloatSetting wallsRange = settings().decimal("walls-range", "Walls range", 0, 6, 0.1f, 4);
    private final BooleanSetting predictMovement = settings().bool("predict-movement", "Predict movement", true);
    private final IntSetting ticksToPredict = settings().integer("ticks-to-predict", "Ticks to predict", 1, 30, 5);
    private final BooleanSetting doubles =
            settings().bool("doubles", "Doubles", false).describedAs("Also webs the target's upper hitbox.");
    private final BooleanSetting rotate = settings().bool("rotate", "Rotate", true);

    public AutoWeb() {
        super("auto-web", "Auto Web", "Automatically places webs on other players.", MeteorCategory.COMBAT);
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
        EntityView target = firstTarget(game);
        if (target == null) {
            return;
        }

        double px = target.x() + (predictMovement.get() ? target.velX() * ticksToPredict.get() : 0);
        double py = target.y() + (predictMovement.get() ? target.velY() * ticksToPredict.get() : 0);
        double pz = target.z() + (predictMovement.get() ? target.velZ() * ticksToPredict.get() : 0);
        int bx = (int) Math.floor(px);
        int by = (int) Math.floor(py);
        int bz = (int) Math.floor(pz);

        if (inRange(self, world, bx, by, bz)) {
            place(self, world, bx, by, bz);
        }
        if (doubles.get() && inRange(self, world, bx, by + 1, bz)) {
            place(self, world, bx, by + 1, bz);
        }
    }

    private EntityView firstTarget(MeteorGame game) {
        for (EntityView entity : EntityUtils.targets(
                game, targetRange.get(), e -> EntityUtils.combatTarget(e, true, false, false, false))) {
            return entity;
        }
        return null;
    }

    /** Whether the cell is inside place range and visible (or inside the walls range). */
    private boolean inRange(SelfView self, WorldView world, int x, int y, int z) {
        if (!world.block(x, y, z).isReplaceable() || y >= world.buildHeight()) {
            return false;
        }
        double cx = x + 0.5;
        double cy = y + 0.5;
        double cz = z + 0.5;
        double distance = Math.sqrt(Utils.distanceSquared(self.x(), self.eyeY(), self.z(), cx, cy, cz));
        if (distance > placeRange.get()) {
            return false;
        }
        meteorport.game.HitView hit = world.raycast(
                self.x(), self.eyeY(), self.z(), cx - self.x(), cy - self.eyeY(), cz - self.z(), distance);
        return "block".equals(hit.kind()) || distance <= wallsRange.get();
    }

    /** Webs one cell, clicked against its nearest solid neighbour. */
    private void place(SelfView self, WorldView world, int x, int y, int z) {
        int[][] candidates = {{x, y - 1, z}, {x, y, z - 1}, {x, y, z + 1}, {x - 1, y, z}, {x + 1, y, z}};
        String[] faces = {"up", "south", "north", "east", "west"};
        for (int i = 0; i < candidates.length; i++) {
            if (!world.block(candidates[i][0], candidates[i][1], candidates[i][2])
                    .isSolid()) {
                continue;
            }
            if (InvUtils.selectItem(this, self, WEB) < 0) {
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
                Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_MEDIUM, 1, false);
            }
            self.useBlock(candidates[i][0], candidates[i][1], candidates[i][2], faces[i], false);
            InvUtils.restore(this, self);
            return;
        }
    }
}
