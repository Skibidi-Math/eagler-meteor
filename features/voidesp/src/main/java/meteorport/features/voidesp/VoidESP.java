package meteorport.features.voidesp;

import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ColorSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.RenderUtils;

/**
 * Void ESP: finds the holes in the world's floor that drop into the void, Meteor's VoidESP.
 *
 * <p>Every few ticks the port scans the columns around the player and marks a column as a hole
 * when its lowest {@code hole-height} blocks are not bedrock: a hole in the bedrock floor, or
 * with the nether-roof setting, a hole in the ceiling at y 127 that drops mobs and items out of
 * the world. Neighbouring holes share their edges, as Meteor's exclude-dir drawing does by
 * drawing each cell once.
 *
 * <p>Known gaps against Meteor 1:1: the world's lowest y isn't in the facade, so the port takes
 * the vanilla floor heights (y -64 in the overworld, y 0 in the Nether and the End); worlds with
 * custom heights are out until {@code WorldView} grows a min-y read. The End is skipped, as
 * Meteor does, since its whole floor is void-proof.
 */
public final class VoidESP extends MeteorModule {

    /** Holes found in the last scan. */
    private final int[] xs = new int[4096];

    private final int[] ys = new int[4096];
    private final int[] zs = new int[4096];
    private int found;
    private int cooldown;

    private final IntSetting horizontalRadius = settings()
            .integer("horizontal-radius", "Horizontal radius", 0, 128, 64)
            .describedAs("How many blocks around you are searched.");
    private final IntSetting holeHeight = settings()
            .integer("hole-height", "Hole height", 1, 5, 1)
            .describedAs("How many of the lowest blocks must be missing for a hole.");
    private final IntSetting scanInterval = settings().integer("scan-interval", "Scan interval (ticks)", 1, 100, 20);
    private final BooleanSetting netherRoof = settings()
            .bool("nether-roof", "Nether roof", true)
            .describedAs("Also looks for holes in the Nether's ceiling.");

    private final ColorSetting fillColor = settings().add(new ColorSetting("fill-color", "Fill", 0xE11919, true));
    private final ColorSetting lineColor = settings().add(new ColorSetting("line-color", "Lines", 0xE119FF, true));

    public VoidESP() {
        super("void-esp", "Void ESP", "Marks the holes in the bedrock that lead to the void.", MeteorCategory.RENDER);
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
        String dimension = world.dimension();
        if (dimension.endsWith("the_end")) {
            return;
        }
        boolean nether = dimension.endsWith("the_nether");
        int floorY = nether ? 0 : -64;
        int radius = horizontalRadius.get();
        int baseX = (int) Math.floor(self.x());
        int baseZ = (int) Math.floor(self.z());
        for (int x = baseX - radius; x <= baseX + radius; x++) {
            for (int z = baseZ - radius; z <= baseZ + radius; z++) {
                if (!world.isLoaded(x, z)) {
                    continue;
                }
                if (isFloorHole(world, x, floorY, z)) {
                    record(x, floorY, z);
                }
                if (nether && netherRoof.get() && isRoofHole(world, x, z)) {
                    record(x, 127, z);
                }
            }
        }
    }

    /** Whether the column's lowest {@code holeHeight} blocks above the floor are not bedrock. */
    private boolean isFloorHole(WorldView world, int x, int y, int z) {
        for (int i = 0; i < holeHeight.get(); i++) {
            if (world.block(x, y + i, z).id().endsWith("bedrock")) {
                return false;
            }
        }
        return true;
    }

    /** Whether the column's highest {@code holeHeight} blocks under the Nether roof are not bedrock. */
    private boolean isRoofHole(WorldView world, int x, int z) {
        for (int i = 0; i < holeHeight.get(); i++) {
            if (world.block(x, 127 - i, z).id().endsWith("bedrock")) {
                return false;
            }
        }
        return true;
    }

    private void record(int x, int y, int z) {
        if (found == xs.length) {
            return;
        }
        xs[found] = x;
        ys[found] = y;
        zs[found] = z;
        found++;
    }

    private void onWorld(WorldCanvas canvas) {
        MeteorGame game = meteor();
        if (game == null || game.self() == null) {
            return;
        }
        for (int i = 0; i < found; i++) {
            RenderUtils.box(
                    canvas, xs[i], ys[i], zs[i], xs[i] + 1, ys[i] + 1, zs[i] + 1, lineColor.get(), fillColor.get());
        }
    }
}
