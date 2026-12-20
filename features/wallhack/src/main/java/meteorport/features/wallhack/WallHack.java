package meteorport.features.wallhack;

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
 * WallHack: makes the blocks you choose translucent, Meteor's WallHack.
 *
 * <p>The chosen occluders — stone, deepslate, dirt and friends — are drawn as see-through ghosts
 * on the world canvas at the chosen opacity, the same mechanism the port's Xray uses; nothing
 * shows until you switch a block on or raise the opacity, exactly Meteor's empty block list and
 * opacity of zero do. Toggling the module or a block re-meshes what the canvas holds.
 *
 * <p>Known gaps against Meteor 1:1: Meteor gives the client's own section meshes the opacity and
 * forces the blocks fully lit (its level-extractor mixin), so the whole world stays translucent
 * with no radius; the facade can't restyle the world's meshes (docs/meteor/PATCHES.md, P-34), so
 * the port draws its ghosts over a radius around you and the blocks behind them stay drawn.
 * Meteor's chunk-occlusion toggle (caves occluding underground) rides the same section meshes and
 * waits on that hook too.
 */
public final class WallHack extends MeteorModule implements BlockGhosts {

    private final IntSetting opacity = settings()
            .integer("opacity", "Opacity", 0, 255, 0)
            .describedAs("How see-through the chosen blocks are drawn.");
    private final IntSetting radius = settings()
            .integer("radius", "Radius", 16, 128, 48)
            .describedAs("How far around you the ghosts reach (Meteor's are unbounded).");
    @SuppressWarnings("UnusedVariable") // rides the section-mesh hook, P-34
    private final BooleanSetting occludeChunks =
            settings().bool("occlude-chunks", "Occlude chunks", false)
                    .describedAs("Whether caves occlude underground (waits on the section-mesh hook).");

    // The occluders, one toggle each: Meteor's block list, empty until you pick.
    private final BooleanSetting stone = settings().bool("stone", "Stone", false);
    private final BooleanSetting deepslate = settings().bool("deepslate", "Deepslate", false);
    private final BooleanSetting dirt = settings().bool("dirt", "Dirt", false);
    private final BooleanSetting grass = settings().bool("grass-block", "Grass block", false);
    private final BooleanSetting sand = settings().bool("sand", "Sand", false);
    private final BooleanSetting gravel = settings().bool("gravel", "Gravel", false);
    private final BooleanSetting netherrack = settings().bool("netherrack", "Netherrack", false);
    private final BooleanSetting endStone = settings().bool("end-stone", "End stone", false);

    /** Block ids resolved into the game's state numbers, filled on demand at mesh time. */
    private final HashMap<String, Integer> palette = new HashMap<>();

    /** The ghosts' mesh revision: bumped when the player crosses a section or the module toggles. */
    private long revision;
    private long lastSection = Long.MIN_VALUE;
    /** The radius the region was built with, read by the renderer between ticks. */
    private int regionRadius = 48;

    public WallHack() {
        super("wall-hack", "Wall Hack", "Makes blocks translucent.", MeteorCategory.RENDER);
        tickEveryTick();
        on(Events.WORLD, this::onWorld);
    }

    @Override
    protected void onEnable() {
        revision++;
    }

    @Override
    protected void onDisable() {
        palette.clear();
        revision++;
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null || game.self() == null) {
            return;
        }
        regionRadius = radius.get();
        SelfView self = game.self();
        long section =
                (((long) Math.floor(self.x()) >> 4) << 40) | (((long) Math.floor(self.y()) >> 4) << 20)
                        | ((long) Math.floor(self.z()) >> 4);
        if (section != lastSection) {
            lastSection = section;
            revision++;
        }
    }

    /** Whether the block id is one of the toggled occluders. */
    private boolean isTarget(String id) {
        return (stone.get() && id.equals("minecraft:stone"))
                || (deepslate.get()
                        && (id.equals("minecraft:deepslate") || id.equals("minecraft:cobbled_deepslate")))
                || (dirt.get() && id.equals("minecraft:dirt"))
                || (grass.get() && id.equals("minecraft:grass_block"))
                || (sand.get() && id.equals("minecraft:sand"))
                || (gravel.get() && id.equals("minecraft:gravel"))
                || (netherrack.get() && id.equals("minecraft:netherrack"))
                || (endStone.get() && id.equals("minecraft:end_stone"));
    }

    private void onWorld(WorldCanvas canvas) {
        MeteorGame game = meteor();
        if (game == null || game.self() == null) {
            return;
        }
        canvas.ghosts(this, opacity.get(), regionRadius);
    }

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
        if (game == null || game.worldView() == null) {
            return Blocks.AIR;
        }
        WorldView world = game.worldView();
        String id = world.block(x, y, z).id();
        if (!isTarget(id)) {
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
