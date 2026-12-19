package meteorport.features.blockesp;

import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ColorSetting;
import incari.framework.setting.FloatSetting;
import incari.framework.setting.IntSetting;
import incari.framework.setting.StringSetting;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.RenderUtils;

/**
 * BlockESP: renders the blocks you name through walls, Meteor's BlockESP.
 *
 * <p>The module scans the blocks around the player every few ticks ({@code scan-radius} every
 * {@code scan-interval} ticks, as StorageESP does) and draws the ones on the block list as boxes
 * on the world canvas, with a fill and optional tracer lines. The block list is one string of
 * block ids separated by commas until the settings screen renders text lists, and the per-block
 * configs are the one shared color pair, so the module keeps Meteor's look at its default.
 *
 * <p>Known gaps against Meteor 1:1: Meteor's block-list setting carries a config per block
 * (shape mode, line and side colors, tracers each) and its search runs over whole chunks on a
 * worker thread, refreshed by the block-update event; the port has no block-update event or
 * chunk read, so the scan is periodic over the radius (docs/meteor/PATCHES.md), and rainbow
 * colors aren't ported.
 */
public final class BlockESP extends MeteorModule {

    private static final int MAX_BLOCKS = 1024;

    /** Splits the block list; {@code ,} is no regex. */
    private static final java.util.regex.Pattern LIST_SPLIT = java.util.regex.Pattern.compile(",");

    private final StringSetting blocks = settings()
            .add(new StringSetting("blocks", "Blocks", ""))
            .describedAs("Block ids to search for, separated by commas.");
    private final BooleanSetting tracersSetting =
            settings().bool("tracers", "Tracers", false).describedAs("Draws a line to each found block.");
    private final IntSetting scanRadius = settings()
            .integer("scan-radius", "Scan radius", 1, 32, 16)
            .describedAs("How many blocks around you are searched.");
    private final IntSetting scanInterval = settings().integer("scan-interval", "Scan interval (ticks)", 1, 100, 20);
    private final IntSetting verticalRange = settings().integer("vertical-range", "Vertical range", 1, 16, 6);
    private final FloatSetting fadeDistance = settings()
            .decimal("fade-distance", "Fade distance", 0, 32, 1, 16)
            .describedAs("Where the outline begins to fade with distance.");
    private final ColorSetting color = settings().add(new ColorSetting("color", "Color", 0x00FFC8, true));

    /** The parsed block ids, rebuilt when the list or the module changes. */
    private final Set<String> wanted = new HashSet<>();

    /** The found blocks, flat arrays the render loop only reads. */
    private final int[] xs = new int[MAX_BLOCKS];

    private final int[] ys = new int[MAX_BLOCKS];
    private final int[] zs = new int[MAX_BLOCKS];
    private int found;
    private int cooldown;

    public BlockESP() {
        super("blockesp", "Block ESP", "Renders specified blocks through walls.", MeteorCategory.RENDER);
        tickEveryTick();
        on(Events.WORLD, this::onWorld);
        blocks.onChange(this::parseBlocks);
    }

    @Override
    protected void onEnable() {
        parseBlocks();
        found = 0;
        cooldown = 0;
    }

    @Override
    protected void onDisable() {
        found = 0;
        wanted.clear();
    }

    /** The list's ids, lowercased with {@code minecraft:} added where it was left off. */
    @SuppressWarnings("StringSplitter")
    private void parseBlocks() {
        wanted.clear();
        for (String part : LIST_SPLIT.split(blocks.get())) {
            String id = part.trim().toLowerCase(Locale.ROOT);
            if (id.isEmpty()) {
                continue;
            }
            wanted.add(id.indexOf(':') < 0 ? "minecraft:" + id : id);
        }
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
        if (wanted.isEmpty()) {
            return;
        }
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
                    if (!wanted.contains(world.block(x, y, z).id()) || found == MAX_BLOCKS) {
                        continue;
                    }
                    xs[found] = x;
                    ys[found] = y;
                    zs[found] = z;
                    found++;
                }
            }
        }
    }

    private void onWorld(WorldCanvas canvas) {
        MeteorGame game = meteor();
        if (game == null || game.self() == null || wanted.isEmpty()) {
            return;
        }
        int line = RenderUtils.withAlpha(color.get(), 255);
        int fill = RenderUtils.withAlpha(color.get(), 25);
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
            int argb = fade <= 0 || distance >= fade
                    ? line
                    : RenderUtils.withAlpha(color.get(), (int) (distance / fade * 255));
            RenderUtils.box(canvas, x, y, z, x + 1, y + 1, z + 1, argb, fill);
            if (tracersSetting.get()) {
                RenderUtils.line(canvas, cameraX, cameraY, cameraZ, x + 0.5, y + 0.5, z + 0.5, argb);
            }
        }
    }
}
