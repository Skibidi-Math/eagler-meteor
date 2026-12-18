package meteorport.features.holefiller;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.FloatSetting;
import incari.framework.setting.IntSetting;
import java.util.ArrayList;
import java.util.List;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.BlockStateView;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.EntityUtils;
import meteorport.util.InvUtils;
import meteorport.util.Rotations;
import meteorport.util.Utils;

/**
 * Hole Filler: fills the safe holes around you so nobody can hide in one, Meteor's Hole Filler.
 *
 * <p>The port scans a horizontal radius around your feet for hole cells: a replaceable cell with
 * air above, blast-resistant walls on all four sides and below (a single hole), or one open side
 * into a second such cell (a double hole, when {@code doubles} is on). With {@code smart} on, a
 * hole is only filled while a player stands in or walks toward it (with movement prediction); the
 * blocks come from the hotbar's obsidian family, placed at the delay and rate configured.
 *
 * <p>Known gaps against Meteor 1:1: the block list is fixed (no list settings), the force-fill
 * keybind is dropped, the render overlay is dropped, and blast resistance is approximated from
 * hardness (obsidian family and bedrock count as resistant) since the facade doesn't expose the
 * resistance value (docs/meteor/PATCHES.md, P-29).
 */
public final class HoleFiller extends MeteorModule {

    private static final String[] BLOCKS = {
        "minecraft:obsidian", "minecraft:crying_obsidian", "minecraft:netherite_block"
    };

    private final IntSetting searchRadius = settings().integer("search-radius", "Search radius", 0, 6, 5);
    private final FloatSetting placeRange = settings().decimal("place-range", "Place range", 0, 6, 0.1f, 4.5f);
    private final BooleanSetting doubles = settings().bool("doubles", "Doubles", true);
    private final BooleanSetting rotate = settings().bool("rotate", "Rotate", false);
    private final IntSetting placeDelay = settings().integer("place-delay", "Place delay (ticks)", 0, 20, 1);
    private final IntSetting blocksPerTick = settings().integer("blocks-per-tick", "Blocks per tick", 1, 5, 3);
    private final BooleanSetting smart = settings().bool("smart", "Smart", true);
    private final BooleanSetting ignoreSafe = settings()
            .bool("ignore-safe", "Ignore safe", true)
            .describedAs("Skips players already surrounded by blast-resistant walls.");
    private final BooleanSetting onlyMoving = settings().bool("only-moving", "Only moving", true);
    private final FloatSetting targetRange = settings().decimal("target-range", "Target range", 0, 10, 0.5f, 7);
    private final FloatSetting feetRange = settings().decimal("feet-range", "Feet range", 0, 4, 0.1f, 1.5f);
    private final BooleanSetting predictMovement = settings().bool("predict-movement", "Predict movement", true);
    private final IntSetting ticksToPredict = settings().integer("ticks-to-predict", "Ticks to predict", 1, 30, 10);

    private final List<int[]> holes = new ArrayList<>();
    private int timer;

    public HoleFiller() {
        super("hole-filler", "Hole Filler", "Fills holes with specified blocks.", MeteorCategory.COMBAT);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        timer = 0;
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
        holes.clear();
        if (findBlock(self) < 0) {
            return;
        }

        int fx = (int) Math.floor(self.x());
        int fy = (int) Math.floor(self.y());
        int fz = (int) Math.floor(self.z());
        int radius = searchRadius.get();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                scanColumn(world, self, fx + dx, fz + dz, fy);
            }
        }
        if (timer > 0 || holes.isEmpty()) {
            timer--;
            return;
        }

        int placedCount = 0;
        for (int[] hole : holes) {
            if (placedCount >= blocksPerTick.get()) {
                break;
            }
            if (placeOne(self, world, hole[0], hole[1], hole[2])) {
                placedCount++;
            }
        }
        timer = placeDelay.get();
    }

    /** Scans the cells of one column for single and double holes near a target. */
    private void scanColumn(WorldView world, SelfView self, int x, int z, int feetY) {
        for (int y = feetY - 1; y <= feetY + 1; y++) {
            if (!validHole(world, self, x, y, z)) {
                continue;
            }
            int blastWalls = 0;
            int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            int openSide = -1;
            for (int i = 0; i < sides.length; i++) {
                BlockStateView wall = world.block(x + sides[i][0], y, z + sides[i][1]);
                if (blastResistant(wall)) {
                    blastWalls++;
                } else if (openSide < 0 && doubles.get() && doubleHole(world, self, x, y, z, i)) {
                    openSide = i;
                } else {
                    return;
                }
            }
            if (!blastResistant(world.block(x, y - 1, z))) {
                continue;
            }
            if (blastWalls == 4) {
                holes.add(new int[] {x, y, z});
            } else if (openSide >= 0 && doubles.get()) {
                holes.add(new int[] {x, y, z});
            }
        }
    }

    /**
     * Whether the cell across side {@code i} forms a real double hole: replaceable with air
     * above, and its own three far walls blast-resistant (Meteor requires 8 resistant surrounds
     * around the pair, so cave mouths don't count as holes).
     */
    private boolean doubleHole(WorldView world, SelfView self, int x, int y, int z, int side) {
        int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        int nx = x + sides[side][0];
        int nz = z + sides[side][1];
        if (!validHole(world, self, nx, y, nz)) {
            return false;
        }
        if (!blastResistant(world.block(nx, y - 1, nz))) {
            return false;
        }
        for (int i = 0; i < sides.length; i++) {
            if (i == side) {
                continue; // the shared opening back to the first cell
            }
            if (!blastResistant(world.block(nx + sides[i][0], y, nz + sides[i][1]))) {
                return false;
            }
        }
        return true;
    }

    /** A cell a block may go into, in reach, air above, and (smart) with a target near. */
    private boolean validHole(WorldView world, SelfView self, int x, int y, int z) {
        if (!world.block(x, y, z).isReplaceable()
                || !world.block(x, y + 1, z).isReplaceable()
                || y >= world.buildHeight()
                || Utils.distanceSquared(self.x(), self.y(), self.z(), x + 0.5, y + 1, z + 0.5)
                        > placeRange.get() * placeRange.get()) {
            return false;
        }
        if (!smart.get()) {
            return true;
        }
        MeteorGame game = meteor();
        if (game == null) {
            return false;
        }
        for (EntityView target : EntityUtils.targets(
                game, targetRange.get(), e -> EntityUtils.combatTarget(e, true, false, false, false))) {
            if (ignoreSafe.get() && isSurrounded(world, target)) {
                continue;
            }
            if (onlyMoving.get() && target.velX() == 0 && target.velY() == 0 && target.velZ() == 0) {
                continue;
            }
            double px = target.x() + (predictMovement.get() ? target.velX() * ticksToPredict.get() : 0);
            double py = target.y() + (predictMovement.get() ? target.velY() * ticksToPredict.get() : 0);
            double pz = target.z() + (predictMovement.get() ? target.velZ() * ticksToPredict.get() : 0);
            double dx = px - (x + 0.5);
            double dy = py - (y + 1.0);
            double dz = pz - (z + 0.5);
            if (Math.sqrt(dx * dx + dy * dy + dz * dz) < feetRange.get()) {
                return true;
            }
        }
        return false;
    }

    /** Meteor's surrounded check: all four side walls of the target's feet are blast resistant. */
    private boolean isSurrounded(WorldView world, EntityView target) {
        int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        int x = (int) Math.floor(target.x());
        int y = (int) Math.floor(target.y());
        int z = (int) Math.floor(target.z());
        for (int[] side : sides) {
            if (!blastResistant(world.block(x + side[0], y, z + side[1]))) {
                return false;
            }
        }
        return true;
    }

    /** Hardness stands in for explosion resistance: obsidian family and bedrock pass. */
    private static boolean blastResistant(BlockStateView block) {
        return block.hardness() < 0 || block.hardness() >= 50;
    }

    private static int findBlock(SelfView self) {
        for (String block : BLOCKS) {
            int slot = InvUtils.findHotbar(self, block);
            if (slot >= 0) {
                return slot;
            }
        }
        return -1;
    }

    /** Swaps to a filler block and clicks the hole against its solid neighbour. */
    private boolean placeOne(SelfView self, WorldView world, int x, int y, int z) {
        int[][] candidates = {{x, y - 1, z}, {x, y, z - 1}, {x, y, z + 1}, {x - 1, y, z}, {x + 1, y, z}};
        String[] faces = {"up", "south", "north", "east", "west"};
        for (int i = 0; i < candidates.length; i++) {
            BlockStateView support = world.block(candidates[i][0], candidates[i][1], candidates[i][2]);
            if (!support.isSolid()) {
                continue;
            }
            for (String block : BLOCKS) {
                if (InvUtils.selectItem(this, self, block) < 0) {
                    continue;
                }
                if (rotate.get()) {
                    Rotations.Rotation aim = Rotations.to(
                            self.x(),
                            self.eyeY(),
                            self.z(),
                            candidates[i][0] + 0.5,
                            candidates[i][1] + 0.5,
                            candidates[i][2] + 0.5);
                    Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_LOW, 1, false);
                }
                boolean placed = self.useBlock(candidates[i][0], candidates[i][1], candidates[i][2], faces[i], false);
                InvUtils.restore(this, self);
                return placed;
            }
        }
        return false;
    }
}
