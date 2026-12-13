package meteorport.features.xray;

import incari.framework.event.Events;
import incari.framework.game.Blocks;
import incari.framework.hud.BlockGhosts;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import java.util.HashMap;
import java.util.Map;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;

/**
 * Xray: shows the ores through the stone, Meteor's Xray.
 *
 * <p>The port draws the whitelisted ores as see-through ghosts on the world canvas: an inner
 * {@link BlockGhosts} hands the canvas each ore's block state, read from the world at mesh time
 * and resolved once per ore id into the game's state numbers. The ore list is Meteor's, given as
 * toggles per ore; the scan walks the blocks around the player every {@code scan-interval} ticks
 * and only re-meshes when what it found changed (a checksum over the found positions).
 *
 * <p>Known gaps against Meteor 1:1: Meteor hides every other block by giving the client's
 * section meshes an opacity and forces ores fully lit (its level-extractor mixin); the facade
 * can't restyle the world's own meshes, so the stone stays drawn and the ghosts are laid over
 * it. Fluid opacity, exposed-only, and the ambient-occlusion override are the same hook. What
 * shows is what Meteor's WallHack shows; full Xray needs the section-transparency hook.
 */
public final class Xray extends MeteorModule implements BlockGhosts {

    private final IntSetting radius = settings()
            .integer("radius", "Radius", 8, 48, 24)
            .describedAs("How many blocks around you are searched and ghosted.");
    private final IntSetting scanInterval = settings().integer("scan-interval", "Scan interval (ticks)", 1, 100, 20);
    private final IntSetting alpha =
            settings().integer("opacity", "Opacity", 10, 255, 200).describedAs("How see-through the ore ghosts are.");

    private final BooleanSetting coal = settings().bool("coal", "Coal", true);
    private final BooleanSetting copper = settings().bool("copper", "Copper", true);
    private final BooleanSetting iron = settings().bool("iron", "Iron", true);
    private final BooleanSetting gold = settings().bool("gold", "Gold", true);
    private final BooleanSetting redstone = settings().bool("redstone", "Redstone", true);
    private final BooleanSetting lapis = settings().bool("lapis", "Lapis", true);
    private final BooleanSetting diamond = settings().bool("diamond", "Diamond", true);
    private final BooleanSetting emerald = settings().bool("emerald", "Emerald", true);
    private final BooleanSetting quartz = settings().bool("quartz", "Quartz", true);
    private final BooleanSetting netherGold = settings().bool("nether-gold", "Nether gold", true);
    private final BooleanSetting ancientDebris = settings().bool("ancient-debris", "Ancient debris", true);

    /** Ore block ids resolved into the game's state numbers, filled on demand at mesh time. */
    private final HashMap<String, Integer> palette = new HashMap<>();

    private int cooldown;
    /** Bumped whenever the ores in the region change: the ghosts' mesh revision. */
    private long revision;
    /** The last scan's checksum and whether it found anything, to notice changes. */
    private long lastCheck = Long.MIN_VALUE;

    private boolean lastFound;
    /** The radius the region was built with, read by the renderer between ticks. */
    private int regionRadius = 24;

    public Xray() {
        super("xray", "Xray", "Shows the ores you whitelist through the walls.", MeteorCategory.RENDER);
        tickEveryTick();
        on(Events.WORLD, this::onWorld);
    }

    @Override
    protected void onEnable() {
        cooldown = 0;
        revision++;
    }

    @Override
    protected void onDisable() {
        palette.clear();
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null || game.self() == null || game.worldView() == null) {
            return;
        }
        regionRadius = radius.get();
        if (--cooldown > 0) {
            return;
        }
        cooldown = scanInterval.get();
        rescan(game.self(), game.worldView());
    }

    /** Re-checks the region and bumps the revision when the ores in it changed. */
    private void rescan(SelfView self, WorldView world) {
        int range = regionRadius;
        int baseX = (int) Math.floor(self.x());
        int baseY = (int) Math.floor(self.y());
        int baseZ = (int) Math.floor(self.z());
        long check = 0;
        boolean found = false;
        for (int x = baseX - range; x <= baseX + range; x++) {
            for (int z = baseZ - range; z <= baseZ + range; z++) {
                for (int y = baseY - range; y <= baseY + range; y++) {
                    if (!isOre(world.block(x, y, z).id())) {
                        continue;
                    }
                    found = true;
                    check = check * 31 + ((x & 0x3FF) << 20) + ((y & 0x3FF) << 10) + (z & 0x3FF);
                }
            }
        }
        if (found != lastFound || (found && check != lastCheck)) {
            lastFound = found;
            lastCheck = check;
            revision++;
        }
    }

    /** Whether the block id is one of the toggled ores. */
    private boolean isOre(String id) {
        if (id.endsWith("ancient_debris")) {
            return ancientDebris.get();
        }
        if (id.endsWith("nether_gold_ore")) {
            return netherGold.get();
        }
        if (id.endsWith("nether_quartz_ore")) {
            return quartz.get();
        }
        if (id.endsWith("_ore")) {
            if (id.contains("coal")) return coal.get();
            if (id.contains("copper")) return copper.get();
            if (id.contains("iron")) return iron.get();
            if (id.contains("gold")) return gold.get();
            if (id.contains("redstone")) return redstone.get();
            if (id.contains("lapis")) return lapis.get();
            if (id.contains("diamond")) return diamond.get();
            if (id.contains("emerald")) return emerald.get();
        }
        return false;
    }

    private void onWorld(WorldCanvas canvas) {
        MeteorGame game = meteor();
        if (game == null || game.self() == null) {
            return;
        }
        canvas.ghosts(this, alpha.get(), regionRadius);
    }

    // The ghosts the canvas meshes, over the region around where the player last stood.

    private int bound(int axis, int sign) {
        MeteorGame game = meteor();
        if (game == null || game.self() == null) {
            return 0;
        }
        SelfView self = game.self();
        int base = axis == 0
                ? (int) Math.floor(self.x())
                : axis == 1 ? (int) Math.floor(self.y()) : (int) Math.floor(self.z());
        return base + sign * regionRadius;
    }

    @Override
    public int minX() {
        return bound(0, -1);
    }

    @Override
    public int minY() {
        return bound(1, -1);
    }

    @Override
    public int minZ() {
        return bound(2, -1);
    }

    @Override
    public int maxX() {
        return bound(0, 1);
    }

    @Override
    public int maxY() {
        return bound(1, 1);
    }

    @Override
    public int maxZ() {
        return bound(2, 1);
    }

    @Override
    public int ghostAt(int x, int y, int z) {
        MeteorGame game = meteor();
        if (game == null || game.self() == null || game.worldView() == null) {
            return Blocks.AIR;
        }
        String id = game.worldView().block(x, y, z).id();
        if (!isOre(id)) {
            return Blocks.AIR;
        }
        Integer state = palette.get(id);
        if (state == null) {
            state = game.blocks().state(id, Map.of(), 0);
            if (state == Blocks.UNKNOWN) {
                state = Blocks.AIR;
            }
            palette.put(id, state);
        }
        return state;
    }

    @Override
    public long revision(int sectionX, int sectionY, int sectionZ) {
        return revision;
    }
}
