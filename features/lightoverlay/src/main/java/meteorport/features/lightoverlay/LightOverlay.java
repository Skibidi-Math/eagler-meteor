package meteorport.features.lightoverlay;

import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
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
 * Light Overlay: shows where mobs can spawn, Meteor's LightOverlay.
 *
 * <p>Every few ticks the port scans the blocks around the player for spawn spots: a full-cube
 * floor, air on it, and air above (two cells of headroom), then draws the diagonal cross on top
 * of each one, as Meteor does. Without block light in the facade the two colors split by the
 * world's clock instead of the light level: the red "spawns now" color through the night hours
 * and the yellow "potential" color by day, which is right for surface spawns but blind to torches.
 *
 * <p>Known gaps against Meteor 1:1: this is the light-level read. Meteor's spawn check asks the
 * world for each block's and sky's light at the spot (its {@code BlockUtils.isValidMobSpawn}),
 * and the light-level setting picks the threshold. The facade's blocks carry no light, so the
 * port can't honor torches, the light-level setting, or caves. Hook: block and sky light at a
 * block position (see the README).
 */
public final class LightOverlay extends MeteorModule {

    /** Spawn spots found in the last scan. */
    private final int[] xs = new int[2048];

    private final int[] ys = new int[2048];
    private final int[] zs = new int[2048];
    private final boolean[] night = new boolean[2048];
    private int found;
    private int cooldown;

    private final IntSetting horizontalRange = settings()
            .integer("horizontal-range", "Horizontal range", 0, 32, 8)
            .describedAs("How many blocks around you are searched.");
    private final IntSetting verticalRange = settings().integer("vertical-range", "Vertical range", 0, 16, 4);
    private final IntSetting scanInterval = settings().integer("scan-interval", "Scan interval (ticks)", 1, 40, 10);

    private final ColorSetting spawnColor = settings().add(new ColorSetting("color", "Spawns now", 0xE11919, true));
    private final ColorSetting potentialColor =
            settings().add(new ColorSetting("potential-color", "Potential", 0xE1E119, true));

    public LightOverlay() {
        super("light-overlay", "Light Overlay", "Shows the blocks mobs can spawn on.", MeteorCategory.RENDER);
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
        boolean dark = isNight(world);
        int range = horizontalRange.get();
        int baseX = (int) Math.floor(self.x());
        int baseY = (int) Math.floor(self.y());
        int baseZ = (int) Math.floor(self.z());
        for (int x = baseX - range; x <= baseX + range; x++) {
            for (int z = baseZ - range; z <= baseZ + range; z++) {
                if (!world.isLoaded(x, z)) {
                    continue;
                }
                for (int y = baseY - verticalRange.get(); y <= baseY + verticalRange.get(); y++) {
                    if (found == xs.length || !spawnSpot(world, x, y, z)) {
                        continue;
                    }
                    xs[found] = x;
                    ys[found] = y;
                    zs[found] = z;
                    night[found] = dark;
                    found++;
                }
            }
        }
    }

    /** A full-cube floor with two cells of air over it, Meteor's shape for a spawn spot. */
    private boolean spawnSpot(WorldView world, int x, int y, int z) {
        if (!world.block(x, y, z).isAir()) {
            return false;
        }
        BlockStateView above = world.block(x, y + 1, z);
        if (!above.isAir()) {
            return false;
        }
        BlockStateView floor = world.block(x, y - 1, z);
        return floor.isFullCube();
    }

    /** The night window of the world's clock: when surface light drops to nothing. */
    private static boolean isNight(WorldView world) {
        long time = Math.floorMod(world.timeOfDay(), 24000);
        return time >= 13000 && time <= 23000;
    }

    private void onWorld(WorldCanvas canvas) {
        MeteorGame game = meteor();
        if (game == null || game.self() == null) {
            return;
        }
        for (int i = 0; i < found; i++) {
            int argb = RenderUtils.withAlpha(night[i] ? spawnColor.get() : potentialColor.get(), 255);
            double x = xs[i];
            double y = ys[i] + 0.0075;
            double z = zs[i];
            RenderUtils.line(canvas, x, y, z, x + 1, y, z + 1, argb);
            RenderUtils.line(canvas, x + 1, y, z, x, y, z + 1, argb);
        }
    }
}
