package meteorport.features.blockesp;

import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.ColorSetting;
import incari.framework.setting.IntSetting;
import incari.framework.setting.StringSetting;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.RenderUtils;

/**
 * Block ESP: marks every block of the chosen kinds around you, DupersUnited's BlockESP.
 *
 * <p>The mod scans a cube around the player (a background thread, rescan on a 60-tick pace or
 * when you move 16 blocks) and draws boxes around the blocks of its selected set, in the color its
 * RGB settings name. The port scans on the module's tick through the facade ({@link
 * WorldView#block}), keeps the found boxes between frames, and draws them on {@link
 * Events#WORLD} with the canvas's box, the way the port's other ESP-class modules do. The mod's
 * block-picker screen becomes a text setting: the ids, comma separated, with or without their
 * {@code minecraft:} prefix.
 *
 * <p>Known gap against the mod 1:1: the mod's invisible-icon markers (particles at matched
 * blocks) and its off-thread scan don't carry over &mdash; the port scans on the tick and caps
 * the drawn boxes instead, so a huge find list stays playable.
 */
public final class BlockESP extends MeteorModule {

    /** How many found boxes draw in a frame; the rest wait for a closer scan. */
    static final int MAX_DRAWN = 5000;

    /** How many blocks a scan looks at before it stops, the mod's render cap in spirit. */
    static final int MAX_SCANNED = 2_000_000;

    private final StringSetting blocks = settings()
            .add(new StringSetting("blocks", "Blocks", ""))
            .describedAs("Comma-separated block ids to mark, with or without minecraft: (the"
                    + " mod's list starts empty: it marks nothing until you name blocks).");
    private final IntSetting range =
            settings().integer("range", "Range", 16, 512, 64).describedAs("How many blocks around you are scanned.");
    private final IntSetting scanInterval = settings()
            .integer("scan-interval", "Scan interval (ticks)", 10, 200, 60)
            .describedAs("Ticks between scans; a 16-block move scans sooner.");
    private final ColorSetting color =
            settings().add(new ColorSetting("color", "Color", 0xFF00FFFF, true)).describedAs("The boxes' color.");

    /** The blocks setting, as the test's window. */
    StringSetting blocksSetting() {
        return blocks;
    }

    /** The found boxes: x, y, z of each block's corner, flat. */
    private final List<long[]> found = new ArrayList<>();

    private Set<String> wanted = Set.of();
    private String wantedText = "";
    private int cooldown;
    private int lastX = Integer.MIN_VALUE;
    private int lastY;
    private int lastZ;

    public BlockESP() {
        super("blockesp", "Block ESP", "Marks the blocks you choose through walls.", MeteorCategory.RENDER);
        tickEveryTick();
        on(Events.WORLD, this::onWorld);
    }

    @Override
    protected void onEnable() {
        found.clear();
        cooldown = scanInterval.get();
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null || game.self() == null || game.worldView() == null) {
            return;
        }
        SelfView self = game.self();
        int x = (int) Math.floor(self.x());
        int y = (int) Math.floor(self.y());
        int z = (int) Math.floor(self.z());
        boolean movedFar = lastX == Integer.MIN_VALUE
                || Math.abs(x - lastX) > 16
                || Math.abs(y - lastY) > 16
                || Math.abs(z - lastZ) > 16;
        if (--cooldown > 0 && !movedFar) {
            return;
        }
        cooldown = scanInterval.get();
        lastX = x;
        lastY = y;
        lastZ = z;
        scan(game.worldView(), x, y, z);
    }

    /** The chosen ids, parsed: the setting's text, lowercased, prefixed where it's missing. */
    @SuppressWarnings("StringSplitter")
    Set<String> wantedBlocks() {
        String text = blocks.get();
        if (!text.equals(wantedText)) {
            wantedText = text;
            Set<String> parsed = new HashSet<>();
            for (String part : text.split(",")) {
                String id = part.trim().toLowerCase(Locale.ROOT);
                if (!id.isEmpty()) {
                    if (!id.contains(":")) {
                        id = "minecraft:" + id;
                    }
                    parsed.add(id);
                }
            }
            wanted = parsed;
        }
        return wanted;
    }

    private void scan(WorldView world, int cx, int cy, int cz) {
        Set<String> wanted = wantedBlocks();
        found.clear();
        if (wanted.isEmpty()) {
            return;
        }
        int range = this.range.get();
        long lookedAt = 0;
        for (int x = cx - range; x <= cx + range; x++) {
            for (int y = cy - range; y <= cy + range; y++) {
                for (int z = cz - range; z <= cz + range; z++) {
                    if (++lookedAt > MAX_SCANNED) {
                        return;
                    }
                    // Unloaded cells read as air, so the scan runs past the world's edges safely.
                    String id = world.block(x, y, z).id();
                    if (wanted.contains(id)) {
                        found.add(new long[] {x, y, z});
                    }
                }
            }
        }
    }

    private void onWorld(WorldCanvas canvas) {
        MeteorGame game = meteor();
        if (game == null || game.self() == null || found.isEmpty()) {
            return;
        }
        int drawn = Math.min(found.size(), MAX_DRAWN);
        for (int i = 0; i < drawn; i++) {
            long[] at = found.get(i);
            int x = (int) at[0];
            int y = (int) at[1];
            int z = (int) at[2];
            RenderUtils.box(canvas, x, y, z, x + 1, y + 1, z + 1, color.get(), color.get());
        }
    }
}
