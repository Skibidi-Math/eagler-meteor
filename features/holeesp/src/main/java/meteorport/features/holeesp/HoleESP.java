package meteorport.features.holeesp;

import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ColorSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.BlockStateView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.RenderUtils;

/**
 * Hole ESP: highlights the safe holes crystal PvP is fought around, Meteor's HoleESP.
 *
 * <p>Every few ticks the port scans the blocks around the player for cells that are empty and
 * walkable: a solid full-cube floor below, solid full-cube walls on all four sides, and air from
 * the feet up through {@code min-height} cells. A double is two such cells side by side whose
 * shared wall stands open and whose outer walls hold, recorded once per pair as two cells, the
 * way Meteor's doubles setting draws them. Each cell is classed by its floor and walls: all
 * bedrock, all obsidian, or mixed, each in its own color, the way Meteor colors them.
 *
 * <p>Known gaps against Meteor 1:1: Meteor only counts walls that blasts can't break (blast
 * resistance 600 and up, with the unbreakable ones bedrock) and draws flat top/bottom quads with
 * gradient walls; the facade has no blast-resistance read and the canvas takes whole block
 * corners, so any solid full cube walls a hole here and the boxes are full cells. Webs inside
 * holes aren't told apart from other walls, and a double is classed per cell, not per pair.
 */
public final class HoleESP extends MeteorModule {

    /** Holes found in the last scan, one cell per entry (a double is two entries). */
    private final int[] xs = new int[512];

    private final int[] ys = new int[512];
    private final int[] zs = new int[512];
    private final byte[] types = new byte[512];
    private int found;
    private int cooldown;

    /** The cell classes, as the scan records them. */
    private static final byte TYPE_BEDROCK = 0;

    private static final byte TYPE_OBSIDIAN = 1;
    private static final byte TYPE_MIXED = 2;

    private final IntSetting horizontalRadius = settings()
            .integer("horizontal-radius", "Horizontal radius", 0, 32, 10)
            .describedAs("How many blocks around you are searched.");
    private final IntSetting verticalRadius = settings().integer("vertical-radius", "Vertical radius", 0, 32, 5);
    private final IntSetting minHeight = settings()
            .integer("min-height", "Min height", 1, 8, 3)
            .describedAs("How many cells of air above a hole must hold.");
    private final IntSetting scanInterval = settings().integer("scan-interval", "Scan interval (ticks)", 1, 40, 10);
    private final BooleanSetting doubles =
            settings().bool("doubles", "Doubles", true).describedAs("Highlights two-cell holes you can stand across.");
    private final BooleanSetting ignoreOwn = settings().bool("ignore-own", "Ignore own", false);

    private final ColorSetting bedrockColor =
            settings().add(new ColorSetting("bedrock-color", "Bedrock", 0x64FF00, true));
    private final ColorSetting obsidianColor =
            settings().add(new ColorSetting("obsidian-color", "Obsidian", 0xFF0000, true));
    private final ColorSetting mixedColor = settings().add(new ColorSetting("mixed-color", "Mixed", 0xFF7F00, true));

    public HoleESP() {
        super("hole-esp", "Hole ESP", "Highlights the holes you would take less damage in.", MeteorCategory.RENDER);
        tickEveryTick();
        on(Events.WORLD, this::onWorld);
    }

    @Override
    protected void onEnable() {
        found = 0;
        cooldown = 0;
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null || game.self() == null || game.worldView() == null) {
            return;
        }
        if (--cooldown > 0) {
            return;
        }
        cooldown = scanInterval.get();
        scan(game.self(), game.worldView());
    }

    private void scan(SelfView self, WorldView world) {
        found = 0;
        int radius = horizontalRadius.get();
        int baseX = (int) Math.floor(self.x());
        int baseY = (int) Math.floor(self.y());
        int baseZ = (int) Math.floor(self.z());
        for (int x = baseX - radius; x <= baseX + radius; x++) {
            for (int z = baseZ - radius; z <= baseZ + radius; z++) {
                for (int y = baseY - verticalRadius.get(); y <= baseY + verticalRadius.get(); y++) {
                    if (ignoreOwn.get() && x == baseX && y == baseY && z == baseZ) {
                        continue;
                    }
                    // Each pair is recorded once, from its cell with the lower x, or the same x
                    // and lower z, so the scan never draws it twice.
                    if (!isCell(world, x, y, z)) {
                        continue;
                    }
                    if (walled(world, x, y, z)) {
                        record(x, y, z, classify(world, x, y, z, x, z));
                    } else if (doubles.get()) {
                        tryDouble(world, x, y, z, x + 1, z);
                        tryDouble(world, x, y, z, x, z + 1);
                    }
                }
            }
        }
    }

    /** Whether the cell is empty over a solid floor with {@code minHeight} cells of air from the feet up. */
    private boolean isCell(WorldView world, int x, int y, int z) {
        BlockStateView at = world.block(x, y, z);
        if (at.isSolid() || at.isLiquid()) {
            return false;
        }
        if (!fullCube(world, x, y - 1, z)) {
            return false;
        }
        for (int i = 1; i < minHeight.get(); i++) {
            BlockStateView above = world.block(x, y + i, z);
            if (above.isSolid() || above.isLiquid()) {
                return false;
            }
        }
        return true;
    }

    /** Whether all four sides of the cell are solid full cubes: a single hole. */
    private boolean walled(WorldView world, int x, int y, int z) {
        return fullCube(world, x - 1, y, z)
                && fullCube(world, x + 1, y, z)
                && fullCube(world, x, y, z - 1)
                && fullCube(world, x, y, z + 1);
    }

    /**
     * Records a double when the neighbour {@code px, pz} is a hole too, the wall between them
     * stands open, and the pair's outer walls are all solid: each cell keeps three of its own.
     */
    private void tryDouble(WorldView world, int x, int y, int z, int px, int pz) {
        if (!isCell(world, px, y, pz) || walled(world, px, y, pz)) {
            return;
        }
        if (x < px) {
            if (!fullCube(world, x - 1, y, z)
                    || !fullCube(world, x, y, z - 1)
                    || !fullCube(world, x, y, z + 1)
                    || !fullCube(world, px + 1, y, pz)
                    || !fullCube(world, px, y, pz - 1)
                    || !fullCube(world, px, y, pz + 1)) {
                return;
            }
        } else {
            if (!fullCube(world, x, y, z - 1)
                    || !fullCube(world, x - 1, y, z)
                    || !fullCube(world, x + 1, y, z)
                    || !fullCube(world, px, y, pz + 1)
                    || !fullCube(world, px - 1, y, pz)
                    || !fullCube(world, px + 1, y, pz)) {
                return;
            }
        }
        record(x, y, z, classify(world, x, y, z, px, pz));
        record(px, y, pz, classify(world, px, y, pz, x, z));
    }

    /** Whether the block fills its whole cell, Meteor's wall-and-floor requirement. */
    private static boolean fullCube(WorldView world, int x, int y, int z) {
        BlockStateView at = world.block(x, y, z);
        return at.isSolid() && at.isFullCube();
    }

    /** Bedrock and obsidian among the floor and the walls the cell owns, as two counts. */
    private byte classify(WorldView world, int x, int y, int z, int partnerX, int partnerZ) {
        int bedrock = 0;
        int obsidian = 0;
        int[] bx = {x, x, x - 1, x + 1, x, x};
        int[] by = {y - 1, y, y, y, y, y};
        int[] bz = {z, z - 1, z, z, z + 1, z};
        for (int i = 0; i < 6; i++) {
            int wx = bx[i];
            int wz = bz[i];
            // The wall shared with the double's partner belongs to that cell.
            if (by[i] == y && wx == partnerX && wz == partnerZ) {
                continue;
            }
            String id = world.block(wx, by[i], wz).id();
            boolean isBedrock = id.endsWith("bedrock");
            boolean isObsidian = id.endsWith("obsidian") || id.endsWith("crying_obsidian");
            if (isBedrock) {
                bedrock++;
            }
            if (isObsidian) {
                obsidian++;
            }
        }
        if (obsidian == 0 && bedrock > 0) {
            return TYPE_BEDROCK;
        }
        if (bedrock == 0 && obsidian > 0) {
            return TYPE_OBSIDIAN;
        }
        return TYPE_MIXED;
    }

    private void record(int x, int y, int z, byte type) {
        if (found == xs.length) {
            return;
        }
        xs[found] = x;
        ys[found] = y;
        zs[found] = z;
        types[found] = type;
        found++;
    }

    private void onWorld(WorldCanvas canvas) {
        MeteorGame game = meteor();
        if (game == null || game.self() == null) {
            return;
        }
        for (int i = 0; i < found; i++) {
            int rgb = color(types[i]);
            RenderUtils.box(
                    canvas,
                    xs[i],
                    ys[i],
                    zs[i],
                    xs[i] + 1,
                    ys[i] + 1,
                    zs[i] + 1,
                    RenderUtils.withAlpha(rgb, 200),
                    RenderUtils.withAlpha(rgb, 100));
        }
    }

    private int color(byte type) {
        return switch (type) {
            case TYPE_BEDROCK -> bedrockColor.get();
            case TYPE_OBSIDIAN -> obsidianColor.get();
            default -> mixedColor.get();
        };
    }
}
