package meteorport.features.selftrap;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.IntSetting;
import java.util.ArrayList;
import java.util.List;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.InvUtils;
import meteorport.util.Rotations;

/**
 * Self Trap: places blocks above your head so crystals can't face-place you, Meteor's Self Trap.
 *
 * <p>The port works out the cells above your own body - the head-cell sides (AntiFacePlace), the
 * single cell above (Top), or both (Full), plus optionally the cell under your feet - keeps the
 * replaceable ones, and fills them one per delay tick with obsidian from the hotbar, rotating
 * server-side onto each placement. {@code turn-off} toggles the module once every position holds
 * a block.
 *
 * <p>Known gaps against Meteor 1:1: the block whitelist is the fixed obsidian family (no list
 * settings), the render overlay is dropped, and centering snaps your motion toward the block
 * centre instead of Meteor's packet-level centering.
 */
public final class SelfTrap extends MeteorModule {

    private enum TopMode {
        /** The head cell's four sides. */
        AntiFacePlace,
        /** Above the head and the head cell's four sides. */
        Full,
        /** Only the cell above the head. */
        Top,
        /** Nothing above. */
        None
    }

    private enum BottomMode {
        /** Under the feet. */
        Single,
        /** Nothing below. */
        None
    }

    private static final String[] BLOCKS = {"minecraft:obsidian", "minecraft:netherite_block"};

    private final ChoiceSetting<TopMode> topMode = settings()
            .choice("top-mode", "Top mode", TopMode.values(), TopMode.Top, mode -> switch (mode) {
                case AntiFacePlace -> "AntiFacePlace";
                case Full -> "Full";
                case Top -> "Top";
                case None -> "None";
            });
    private final ChoiceSetting<BottomMode> bottomMode = settings()
            .choice("bottom-mode", "Bottom mode", BottomMode.values(), BottomMode.None, mode -> switch (mode) {
                case Single -> "Single";
                case None -> "None";
            });
    private final IntSetting delay = settings().integer("place-delay", "Place delay (ticks)", 0, 20, 1);
    private final BooleanSetting center = settings().bool("center", "Center", true);
    private final BooleanSetting turnOff = settings().bool("turn-off", "Turn off", true);
    private final BooleanSetting rotate = settings().bool("rotate", "Rotate", true);

    private final List<int[]> positions = new ArrayList<>();
    private int timer;
    private boolean placed;

    public SelfTrap() {
        super("self-trap", "Self Trap", "Places blocks above your head.", MeteorCategory.COMBAT);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        timer = 0;
        placed = false;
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
        if (turnOff.get() && placed && positions.isEmpty()) {
            setEnabled(false);
            return;
        }

        collect(world, self);
        if (center.get() && !positions.isEmpty()) {
            centerOnBlock(self);
        }
        if (positions.isEmpty()) {
            return;
        }
        if (timer++ < delay.get()) {
            return;
        }
        timer = 0;

        int[] pos = positions.get(positions.size() - 1);
        if (placeOne(self, world, pos[0], pos[1], pos[2])) {
            positions.remove(pos);
            placed = true;
        }
    }

    /** The cells around your own body the top and bottom modes name. */
    private void collect(WorldView world, SelfView self) {
        positions.clear();
        int fx = (int) Math.floor(self.x());
        int fy = (int) Math.floor(self.y());
        int fz = (int) Math.floor(self.z());
        switch (topMode.get()) {
            case Full -> {
                add(world, fx, fy + 2, fz);
                add(world, fx + 1, fy + 1, fz);
                add(world, fx - 1, fy + 1, fz);
                add(world, fx, fy + 1, fz + 1);
                add(world, fx, fy + 1, fz - 1);
            }
            case Top -> add(world, fx, fy + 2, fz);
            case AntiFacePlace -> {
                add(world, fx + 1, fy + 1, fz);
                add(world, fx - 1, fy + 1, fz);
                add(world, fx, fy + 1, fz + 1);
                add(world, fx, fy + 1, fz - 1);
            }
            case None -> {}
        }
        if (bottomMode.get() == BottomMode.Single) {
            add(world, fx, fy - 1, fz);
        }
    }

    /** A cell the module may fill: replaceable, under the build height. */
    private void add(WorldView world, int x, int y, int z) {
        if (world.block(x, y, z).isReplaceable() && y < world.buildHeight()) {
            positions.add(new int[] {x, y, z});
        }
    }

    /** Pulls your motion toward the block centre, Meteor's centering made gentle. */
    private void centerOnBlock(SelfView self) {
        double cx = Math.floor(self.x()) + 0.5;
        double cz = Math.floor(self.z()) + 0.5;
        self.setVel((cx - self.x()) * 0.3, self.velY(), (cz - self.z()) * 0.3);
    }

    /** Swaps to a trap block and clicks the cell against its solid neighbour. */
    private boolean placeOne(SelfView self, WorldView world, int x, int y, int z) {
        int[] support = supportFace(world, x, y, z);
        if (support == null) {
            return false;
        }
        for (String block : BLOCKS) {
            int selected = InvUtils.selectItem(this, self, block);
            if (selected < 0) {
                continue;
            }
            if (rotate.get()) {
                Rotations.Rotation aim = Rotations.to(
                        self.x(), self.eyeY(), self.z(), support[0] + 0.5, support[1] + 0.5, support[2] + 0.5);
                Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_MEDIUM, 1, false);
            }
            boolean ok = self.useBlock(support[0], support[1], support[2], faceOf(support[3]), false);
            InvUtils.restore(this, self);
            return ok;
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
