package meteorport.features.autotrap;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.FloatSetting;
import incari.framework.setting.IntSetting;
import java.util.ArrayList;
import java.util.List;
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
 * Auto Trap: traps a player in a box of obsidian, Meteor's Auto Trap.
 *
 * <p>Each tick the port picks the nearest player in range, works out the cells around their body
 * (top modes Full/Top/Face, bottom modes Platform/Full/Single), keeps the ones that are
 * replaceable, in place range and visible (or inside the walls range), sorts them furthest-first,
 * and places them at the delay and rate the settings ask, swapping to obsidian from the hotbar.
 * Furthest-first keeps the box from locking the target inside a gap.
 *
 * <p>Known gaps against Meteor 1:1: the block list is the fixed obsidian family, no render
 * overlay, and the box-intersection check is a distance approximation since the facade has no
 * entity boxes beyond widths. Lowest-health target priority is not ported (nearest only).
 */
public final class AutoTrap extends MeteorModule {

    private enum TopMode {
        /** Above the head and the four sides of the head cell. */
        Full,
        /** Only the cell above the head. */
        Top,
        /** The four sides of the head cell. */
        Face
    }

    private enum BottomMode {
        /** Under the feet and the four diagonal-under cells. */
        Platform,
        /** The feet cell and its four sides. */
        Full,
        /** Only under the feet. */
        Single
    }

    private static final String[] BLOCKS = {"minecraft:obsidian", "minecraft:crying_obsidian"};

    private final FloatSetting targetRange = settings().decimal("target-range", "Target range", 0, 10, 0.1f, 3);
    private final FloatSetting placeRange = settings().decimal("place-range", "Place range", 0, 6, 0.1f, 4);
    private final FloatSetting wallsRange = settings().decimal("walls-range", "Walls range", 0, 6, 0.1f, 4);
    private final IntSetting delay = settings().integer("place-delay", "Place delay (ticks)", 0, 20, 1);
    private final IntSetting blocksPerTick = settings().integer("blocks-per-tick", "Blocks per tick", 1, 5, 1);
    private final ChoiceSetting<TopMode> top = settings()
            .choice("top-blocks", "Top blocks", TopMode.values(), TopMode.Full, mode -> switch (mode) {
                case Full -> "Full";
                case Top -> "Top";
                case Face -> "Face";
            });
    private final ChoiceSetting<BottomMode> bottom = settings()
            .choice("bottom-blocks", "Bottom blocks", BottomMode.values(), BottomMode.Platform, mode -> switch (mode) {
                case Platform -> "Platform";
                case Full -> "Full";
                case Single -> "Single";
            });
    private final BooleanSetting selfToggle = settings().bool("self-toggle", "Self toggle", true);
    private final BooleanSetting rotate = settings().bool("rotate", "Rotate", true);

    private final List<int[]> positions = new ArrayList<>();
    private boolean placedAny;
    private int timer;

    public AutoTrap() {
        super("auto-trap", "Auto Trap", "Traps people in a box to prevent them from moving.", MeteorCategory.COMBAT);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        timer = 0;
        positions.clear();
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
        // Meteor toggles off once at least one trap block went out and this tick has none
        // left to place (the trap is complete). The list is rebuilt every tick, so a
        // start-of-tick emptiness alone proves nothing - the placed flag is what counts.
        if (selfToggle.get() && placedAny && positions.isEmpty()) {
            positions.clear();
            info("Trap placed, disabling.");
            setEnabled(false);
            return;
        }
        EntityView target = firstTarget(game);
        if (target == null) {
            return;
        }

        collect(world, self, target);
        if (positions.isEmpty()) {
            return;
        }
        if (timer++ < delay.get()) {
            return;
        }
        timer = 0;

        int placedCount = 0;
        for (int[] pos : positions) {
            if (placedCount >= blocksPerTick.get()) {
                break;
            }
            if (placeOne(self, world, pos[0], pos[1], pos[2], rotate.get())) {
                placedCount++;
                placedAny = true;
            }
        }
        positions.clear();
    }

    private EntityView firstTarget(MeteorGame game) {
        for (EntityView entity : EntityUtils.targets(
                game, targetRange.get(), e -> EntityUtils.combatTarget(e, true, false, false, false))) {
            return entity;
        }
        return null;
    }

    /** The trap cells around the target, furthest from the player first. */
    private void collect(WorldView world, SelfView self, EntityView target) {
        positions.clear();
        int fx = (int) Math.floor(target.x());
        int fy = (int) Math.floor(target.y());
        int fz = (int) Math.floor(target.z());

        int[][] topCells =
                switch (top.get()) {
                    case Full -> new int[][] {{0, 2, 0}, {1, 1, 0}, {-1, 1, 0}, {0, 1, 1}, {0, 1, -1}};
                    case Top -> new int[][] {{0, 2, 0}};
                    case Face -> new int[][] {{1, 1, 0}, {-1, 1, 0}, {0, 1, 1}, {0, 1, -1}};
                };
        int[][] bottomCells =
                switch (bottom.get()) {
                    case Platform -> new int[][] {{0, -1, 0}, {1, -1, 0}, {-1, -1, 0}, {0, -1, 1}, {0, -1, -1}};
                    case Full -> new int[][] {{0, -1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, -1}, {0, 0, 1}};
                    case Single -> new int[][] {{0, -1, 0}};
                };
        for (int[] cell : topCells) {
            add(world, self, fx + cell[0], fy + cell[1], fz + cell[2]);
        }
        for (int[] cell : bottomCells) {
            add(world, self, fx + cell[0], fy + cell[1], fz + cell[2]);
        }
    }

    /** Keeps replaceable cells in place range and sight (or the walls range). */
    private void add(WorldView world, SelfView self, int x, int y, int z) {
        if (!world.block(x, y, z).isReplaceable() || y >= world.buildHeight()) {
            return;
        }
        double cx = x + 0.5;
        double cy = y + 0.5;
        double cz = z + 0.5;
        double distance = Math.sqrt(Utils.distanceSquared(self.x(), self.eyeY(), self.z(), cx, cy, cz));
        if (distance > placeRange.get()) {
            return;
        }
        meteorport.game.HitView hit = world.raycast(
                self.x(), self.eyeY(), self.z(), cx - self.x(), cy - self.eyeY(), cz - self.z(), distance);
        if (!"block".equals(hit.kind()) && distance > wallsRange.get()) {
            return;
        }
        positions.add(new int[] {x, y, z});
    }

    /** Swaps to a trap block, rotates, and clicks the cell against its solid neighbour. */
    private boolean placeOne(SelfView self, WorldView world, int x, int y, int z, boolean rotate) {
        int[] support = supportFace(world, x, y, z);
        if (support == null) {
            return false;
        }
        for (String block : BLOCKS) {
            int slot = InvUtils.findHotbar(self, block);
            if (slot < 0) {
                continue;
            }
            int old = self.selectedSlot();
            InvUtils.select(self, slot);
            if (rotate) {
                Rotations.Rotation aim = Rotations.to(
                        self.x(), self.eyeY(), self.z(), support[0] + 0.5, support[1] + 0.5, support[2] + 0.5);
                Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_MEDIUM, 1, false);
            }
            boolean placed = self.useBlock(support[0], support[1], support[2], faceOf(support[3]), false);
            InvUtils.select(self, old);
            return placed;
        }
        return false;
    }

    private static String faceOf(int index) {
        return switch (index) {
            case 0 -> "up";
            case 1 -> "south";
            case 2 -> "north";
            case 3 -> "east";
            default -> "west";
        };
    }

    private int[] supportFace(WorldView world, int x, int y, int z) {
        int[][] candidates = {{x, y - 1, z}, {x, y, z - 1}, {x, y, z + 1}, {x - 1, y, z}, {x + 1, y, z}};
        for (int i = 0; i < candidates.length; i++) {
            if (world.block(candidates[i][0], candidates[i][1], candidates[i][2])
                    .isSolid()) {
                return candidates[i];
            }
        }
        return null;
    }
}
