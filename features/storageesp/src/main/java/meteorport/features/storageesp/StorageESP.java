package meteorport.features.storageesp;

import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ColorSetting;
import incari.framework.setting.FloatSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.RenderUtils;

/**
 * Storage ESP: outlines the storage blocks around you, Meteor's StorageESP.
 *
 * <p>The client's world gives the port blocks but no list of block entities, so the module scans
 * the blocks around the player every few ticks ({@code scan-radius}, every {@code scan-interval}
 * ticks) and keeps the found containers in flat arrays the render loop only reads. A block is a
 * container when its block entity's id names one of the families Meteor draws: chests (trapped
 * chests their own color), barrels, shulker boxes, ender chests, and the gray family of furnaces,
 * hoppers, droppers, dispensers, brewing stands, crafters, decorated pots and chiseled
 * bookshelves. Tracers to each container are optional, as in Meteor.
 *
 * <p>Known gaps against Meteor 1:1: the storage-block list becomes the fixed families above with
 * group toggles, the shader mode needs the render pipeline (boxes only), hide-opened needs a
 * block-interact hook the facade doesn't fire, and the double chest's shared outline is drawn as
 * two cells.
 */
public final class StorageESP extends MeteorModule {

    /** Containers found in the last scan. */
    private final int[] xs = new int[1024];

    private final int[] ys = new int[1024];
    private final int[] zs = new int[1024];
    /** The family of the container at the same index: 0 chest, 1 trapped, 2 shulker, 3 ender, 4 other. */
    private final byte[] families = new byte[1024];

    private int found;
    private int cooldown;

    private final IntSetting scanRadius = settings()
            .integer("scan-radius", "Scan radius", 1, 32, 12)
            .describedAs("How many blocks around you are searched.");
    private final IntSetting scanInterval = settings().integer("scan-interval", "Scan interval (ticks)", 1, 100, 10);
    private final IntSetting verticalRange = settings().integer("vertical-range", "Vertical range", 1, 16, 4);
    private final BooleanSetting chests = settings().bool("chests", "Chests", true);
    private final BooleanSetting trappedChests = settings().bool("trapped-chests", "Trapped chests", true);
    private final BooleanSetting shulkers = settings().bool("shulkers", "Shulker boxes", true);
    private final BooleanSetting enderChests = settings().bool("ender-chests", "Ender chests", true);
    private final BooleanSetting others = settings().bool("others", "Furnaces and other", true);
    private final BooleanSetting tracers = settings().bool("tracers", "Tracers", false);
    private final FloatSetting fadeDistance = settings()
            .decimal("fade-distance", "Fade distance", 0, 32, 1, 12)
            .describedAs("Where the outline begins to fade with distance.");

    private final ColorSetting chestColor = settings().add(new ColorSetting("chest-color", "Chests", 0xFFA000, true));
    private final ColorSetting trappedColor =
            settings().add(new ColorSetting("trapped-color", "Trapped chests", 0xFF0000, true));
    private final ColorSetting shulkerColor =
            settings().add(new ColorSetting("shulker-color", "Shulkers", 0xFFA000, true));
    private final ColorSetting enderColor =
            settings().add(new ColorSetting("ender-color", "Ender chests", 0x7800FF, true));
    private final ColorSetting otherColor = settings().add(new ColorSetting("other-color", "Other", 0x8C8C8C, true));

    public StorageESP() {
        super("storage-esp", "Storage ESP", "Outlines the storage blocks around you.", MeteorCategory.RENDER);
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
        int radius = scanRadius.get();
        int baseX = (int) Math.floor(self.x());
        int baseY = (int) Math.floor(self.y());
        int baseZ = (int) Math.floor(self.z());
        for (int x = baseX - radius; x <= baseX + radius; x++) {
            for (int z = baseZ - radius; z <= baseZ + radius; z++) {
                if (!world.isLoaded(x, z)) {
                    continue;
                }
                for (int y = baseY - verticalRange.get(); y <= baseY + verticalRange.get(); y++) {
                    String entity = world.block(x, y, z).blockEntity();
                    if (entity.isEmpty()) {
                        continue;
                    }
                    byte family = family(entity);
                    if (family < 0 || found == positions()) {
                        continue;
                    }
                    xs[found] = x;
                    ys[found] = y;
                    zs[found] = z;
                    families[found] = family;
                    found++;
                }
            }
        }
    }

    /** The array capacity. */
    private int positions() {
        return xs.length;
    }

    /** The family a block entity's id belongs to, or -1 when it isn't drawn. */
    private byte family(String blockEntity) {
        String id = blockEntity;
        if (id.endsWith("trapped_chest")) return trappedChests.get() ? (byte) 1 : -1;
        if (id.endsWith("chest")) return chests.get() ? (byte) 0 : -1;
        if (id.endsWith("shulker_box")) return shulkers.get() ? (byte) 2 : -1;
        if (id.endsWith("ender_chest")) return enderChests.get() ? (byte) 3 : -1;
        if (id.contains("furnace")
                || id.contains("hopper")
                || id.contains("dispenser")
                || id.contains("dropper")
                || id.contains("barrel")
                || id.contains("brewing")
                || id.contains("crafter")
                || id.contains("decorated_pot")
                || id.contains("bookshelf")) {
            return others.get() ? (byte) 4 : -1;
        }
        return -1;
    }

    private void onWorld(WorldCanvas canvas) {
        MeteorGame game = meteor();
        if (game == null || game.self() == null) {
            return;
        }
        double fade = fadeDistance.get();
        double cameraX = canvas.cameraX();
        double cameraY = canvas.cameraY();
        double cameraZ = canvas.cameraZ();
        for (int i = 0; i < found; i++) {
            int x = xs[i];
            int y = ys[i];
            int z = zs[i];
            double distance = Math.sqrt((x + 0.5 - cameraX) * (x + 0.5 - cameraX)
                    + (y + 0.5 - cameraY) * (y + 0.5 - cameraY)
                    + (z + 0.5 - cameraZ) * (z + 0.5 - cameraZ));
            int alpha = fade <= 0 || distance >= fade ? 255 : Math.max(16, (int) (distance / fade * 255));
            int argb = RenderUtils.withAlpha(color(families[i]), alpha);
            RenderUtils.box(canvas, x, y, z, x + 1, y + 1, z + 1, argb, 0);
            if (tracers.get()) {
                RenderUtils.line(canvas, cameraX, cameraY, cameraZ, x + 0.5, y + 0.5, z + 0.5, argb);
            }
        }
    }

    private int color(byte family) {
        return switch (family) {
            case 0 -> chestColor.get();
            case 1 -> trappedColor.get();
            case 2 -> shulkerColor.get();
            case 3 -> enderColor.get();
            default -> otherColor.get();
        };
    }
}
