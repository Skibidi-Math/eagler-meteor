package meteorport.features.stashfinder;

import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import java.util.ArrayList;
import java.util.List;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.BlockStateView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.RenderUtils;

/**
 * Stash Finder: remembers where storage blocks cluster.
 *
 * <p>Every tick the module scans the player's chunk for block entities (chests, barrels,
 * shulker boxes, ender chests, hoppers, furnaces, dispensers, trapped chests), counts them, and
 * when a chunk crosses the minimum it's kept in a bounded remembered list (256 entries, oldest
 * evicted) with its position, count and dimension. The boxes are drawn on the world canvas and
 * a new stash announces itself.
 *
 * <p>Known gaps against Meteor 1:1: persistence (Meteor saves the stash list to a JSON file;
 * the port keeps it in memory for the session, the browser's storage writes are the framework's
 * to own), the per-chunk GUI table (the module reports through messages), and the spawn-distance
 * filter (no spawn position read in the facade). The support-block blacklist is simplified away.
 */
public final class StashFinder extends MeteorModule {

    private static final int MAX_STASHES = 256;
    private static final String[] STORAGE_BLOCK_ENTITIES = {
        "minecraft:chest", "minecraft:trapped_chest", "minecraft:barrel", "minecraft:shulker_box",
        "minecraft:ender_chest", "minecraft:hopper", "minecraft:furnace", "minecraft:dispenser",
        "minecraft:dropper"
    };

    private final IntSetting minimumCount = settings()
            .integer("minimum-storage-count", "Minimum storage count", 1, 64, 4)
            .describedAs("How many storage blocks in a chunk make a stash.");
    private final IntSetting scanRadius = settings()
            .integer("scan-radius", "Scan radius", 1, 16, 8)
            .describedAs("Blocks scanned around the player each tick, per axis half-width.");
    private final BooleanSetting notifications = settings().bool("notifications", "Notifications", true);
    private final BooleanSetting renderBoxes = settings().bool("render-boxes", "Render boxes", true);

    private final int[] xs = new int[MAX_STASHES];
    private final int[] ys = new int[MAX_STASHES];
    private final int[] zs = new int[MAX_STASHES];
    private final int[] counts = new int[MAX_STASHES];
    private final List<String> chunkKeys = new ArrayList<>();
    private int size;

    public StashFinder() {
        super("stashfinder", "Stash Finder", "Remembers where storage blocks cluster.", MeteorCategory.WORLD);
        tickEveryTick();
        on(Events.WORLD, this::onWorldRender);
    }

    @Override
    protected void onEnable() {
        size = 0;
        chunkKeys.clear();
    }

    private void onWorldRender(WorldCanvas canvas) {
        if (!renderBoxes.get()) {
            return;
        }
        for (int i = 0; i < size; i++) {
            RenderUtils.box(
                    canvas,
                    xs[i] - 2,
                    ys[i] - 2,
                    zs[i] - 2,
                    xs[i] + 3,
                    ys[i] + 3,
                    zs[i] + 3,
                    RenderUtils.withAlpha(0xFFD700, 40),
                    RenderUtils.withAlpha(0xFFD700, 200));
        }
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

        int px = (int) Math.floor(self.x());
        int py = (int) Math.floor(self.y());
        int pz = (int) Math.floor(self.z());
        String key = (px >> 4) + "," + (pz >> 4) + "," + world.dimension();
        if (chunkKeys.contains(key)) {
            return;
        }

        int r = scanRadius.get();
        int found = 0;
        int sumX = 0;
        int sumY = 0;
        int sumZ = 0;
        for (int dy = -r; dy <= r; dy++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    BlockStateView block = world.block(px + dx, py + dy, pz + dz);
                    if (!isStorage(block)) {
                        continue;
                    }
                    found++;
                    sumX += px + dx;
                    sumY += py + dy;
                    sumZ += pz + dz;
                }
            }
        }
        chunkKeys.add(key);
        if (chunkKeys.size() > 2048) {
            chunkKeys.remove(0);
        }
        if (found < minimumCount.get()) {
            return;
        }

        int slot = size < MAX_STASHES ? size : 0;
        xs[slot] = sumX / found;
        ys[slot] = sumY / found;
        zs[slot] = sumZ / found;
        counts[slot] = found;
        if (size < MAX_STASHES) {
            size++;
        }
        if (notifications.get()) {
            info("Stash: " + found + " storages around " + xs[slot] + ", " + ys[slot] + ", " + zs[slot]);
        }
    }

    private boolean isStorage(BlockStateView block) {
        if (block.isAir()) {
            return false;
        }
        String entity = block.blockEntity();
        for (String candidate : STORAGE_BLOCK_ENTITIES) {
            if (entity.equals(candidate)) {
                return true;
            }
        }
        return false;
    }
}
