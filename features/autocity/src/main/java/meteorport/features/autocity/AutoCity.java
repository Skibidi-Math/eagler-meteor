package meteorport.features.autocity;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.EntityUtils;
import meteorport.util.InvUtils;
import meteorport.util.Rotations;

/**
 * Auto City: mines the block next to someone's feet so they fall, Meteor's Auto City.
 *
 * <p>On activation the port picks the nearest player in range, finds one of their four side cells
 * whose block is solid with a replaceable cell below (the "city block"), optionally places
 * obsidian support under it, then selects a diamond or netherite pickaxe and turns the server-side
 * rotations onto the block.
 *
 * <p>Known gap against Meteor 1:1: the mining itself needs the block-attack packet hook
 * (docs/meteor/PATCHES.md, P-27): the facade has no start/stop-destroy action, so the module stops
 * after the pickaxe swap and the rotation and logs once, instead of mining. No render, no chat
 * spam, and {@code silent} switch falls back to a plain select (the facade swaps slots visibly).
 */
public final class AutoCity extends MeteorModule {

    private enum SwitchMode {
        /** Select the pickaxe normally. */
        Normal,
        /** Select it and swap back (Meteor's silent; a plain swap here). */
        Silent
    }

    private final FloatSetting targetRange = settings().decimal("target-range", "Target range", 0, 7, 0.1f, 5.5f);
    private final FloatSetting breakRange = settings().decimal("break-range", "Break range", 0, 6, 0.1f, 4.5f);
    private final ChoiceSetting<SwitchMode> switchMode = settings()
            .choice("switch-mode", "Switch mode", SwitchMode.values(), SwitchMode.Normal, mode -> switch (mode) {
                case Normal -> "Normal";
                case Silent -> "Silent";
            });
    private final BooleanSetting support = settings()
            .bool("support", "Support", true)
            .describedAs("Places obsidian under the city block before mining.");
    private final BooleanSetting rotate = settings().bool("rotate", "Rotate", true);

    private EntityView target;
    private int cityX;
    private int cityY;
    private int cityZ;
    private boolean warned;

    public AutoCity() {
        super("auto-city", "Auto City", "Automatically mines blocks next to someone's feet.", MeteorCategory.COMBAT);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        warned = false;
        target = null;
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
        if (target == null || target.dead() || target.distanceTo(self.x(), self.y(), self.z()) > targetRange.get()) {
            target = pickTarget(game);
            if (target == null) {
                setEnabled(false);
                return;
            }
            if (!findCityBlock(world, target, self)) {
                warning("Couldn't find a good block, disabling.");
                setEnabled(false);
                return;
            }
        }

        int pickaxe = pickaxeSlot(self);
        if (pickaxe < 0) {
            error("No pickaxe found... disabling.");
            setEnabled(false);
            return;
        }
        int old = self.selectedSlot();
        InvUtils.select(self, pickaxe);

        if (support.get()) {
            placeSupport(self, world, cityX, cityY - 1, cityZ);
        }
        if (rotate.get()) {
            Rotations.Rotation aim =
                    Rotations.to(self.x(), self.eyeY(), self.z(), cityX + 0.5, cityY + 0.5, cityZ + 0.5);
            Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_MEDIUM, 1, false);
        }
        if (switchMode.get() == SwitchMode.Silent) {
            InvUtils.select(self, old);
        }

        // The destroy step waits on P-27 (block-attack packets): nothing else is possible yet.
        if (!warned) {
            warning("Block-attack packets (P-27) not hooked yet; the mine step is a stub.");
            warned = true;
        }
    }

    private EntityView pickTarget(MeteorGame game) {
        for (EntityView entity : EntityUtils.targets(
                game, targetRange.get(), e -> EntityUtils.combatTarget(e, true, false, false, false))) {
            return entity;
        }
        return null;
    }

    /** One of the target's four side cells: solid, with a replaceable cell below, in break range. */
    private boolean findCityBlock(WorldView world, EntityView target, SelfView self) {
        int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        int fx = (int) Math.floor(target.x());
        int fy = (int) Math.floor(target.y());
        int fz = (int) Math.floor(target.z());
        for (int[] side : sides) {
            int x = fx + side[0];
            int z = fz + side[1];
            if (!world.block(x, fy, z).isSolid() || !world.block(x, fy - 1, z).isReplaceable()) {
                continue;
            }
            if (Math.sqrt(meteorport.util.Utils.distanceSquared(
                            self.x(), self.y(), self.z(), x + 0.5, fy + 0.5, z + 0.5))
                    > breakRange.get()) {
                continue;
            }
            cityX = x;
            cityY = fy;
            cityZ = z;
            return true;
        }
        return false;
    }

    /** Obsidian support under the city block, the way Meteor places it. */
    private void placeSupport(SelfView self, WorldView world, int x, int y, int z) {
        if (!world.block(x, y, z).isReplaceable()
                || y >= world.buildHeight()
                || Math.sqrt(meteorport.util.Utils.distanceSquared(
                                self.x(), self.y(), self.z(), x + 0.5, y + 0.5, z + 0.5))
                        > breakRange.get()) {
            return;
        }
        int obsidian = InvUtils.findHotbar(self, "minecraft:obsidian");
        if (obsidian < 0) {
            return;
        }
        int old = self.selectedSlot();
        InvUtils.select(self, obsidian);
        int[] support = supportFace(world, x, y, z);
        if (support != null) {
            self.useBlock(support[0], support[1], support[2], faceOf(support[3]), false);
        }
        InvUtils.select(self, old);
    }

    /** Faces indexed like the support scan: up, south, north, east, west. */
    private static String faceOf(int index) {
        return switch (index) {
            case 0 -> "up";
            case 1 -> "south";
            case 2 -> "north";
            case 3 -> "east";
            default -> "west";
        };
    }

    /** The neighbour of a cell to click against: x, y, z, face index. */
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

    private static int pickaxeSlot(SelfView self) {
        for (int i = 0; i < 9; i++) {
            String item = self.slot(i).itemId();
            if (item.equals("minecraft:diamond_pickaxe") || item.equals("minecraft:netherite_pickaxe")) {
                return i;
            }
        }
        return -1;
    }
}
