package meteorport.features.tunnelesp;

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
 * Tunnel ESP: highlights the two-way tunnels ice boats and highways travel, Meteor's TunnelESP.
 *
 * <p>Every few ticks the port scans the cells around the player for tunnels, with Meteor's shape:
 * a cell you can walk in (solid floor, air at the feet and head, a block over the head), with
 * both sides of one axis walkable-in and both sides of the other fully walled, so it runs two
 * ways and nowhere else. Found cells sit in flat arrays the render loop only reads.
 *
 * <p>Known gaps against Meteor 1:1: Meteor searches whole chunks on background threads with
 * per-chunk caches and joins neighbouring cells into one box; the port scans a radius around the
 * player on the game thread every {@code scan-interval} ticks and draws each cell, which touches
 * its neighbours but keeps the seams. The height setting doesn't exist here because the canvas
 * takes whole block corners.
 */
public final class TunnelESP extends MeteorModule {

    /** What a tunnel side is, Meteor's TunnelSide. */
    private static final byte WALK = 0;

    private static final byte FULL = 1;
    private static final byte PART = 2;

    private final int[] xs = new int[2048];
    private final int[] ys = new int[2048];
    private final int[] zs = new int[2048];
    private int found;
    private int cooldown;

    private final IntSetting radius =
            settings().integer("radius", "Radius", 4, 48, 24).describedAs("How many blocks around you are searched.");
    private final IntSetting scanInterval = settings().integer("scan-interval", "Scan interval (ticks)", 1, 100, 20);

    private final ColorSetting fillColor = settings().add(new ColorSetting("fill-color", "Fill", 0xFFAF19, true));
    private final ColorSetting lineColor = settings().add(new ColorSetting("line-color", "Lines", 0xFFAF19, true));

    public TunnelESP() {
        super(
                "tunnel-esp",
                "Tunnel ESP",
                "Highlights the tunnels you can walk or boat through.",
                MeteorCategory.RENDER);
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
        int range = radius.get();
        int baseX = (int) Math.floor(self.x());
        int baseY = (int) Math.floor(self.y());
        int baseZ = (int) Math.floor(self.z());
        for (int x = baseX - range; x <= baseX + range; x++) {
            for (int z = baseZ - range; z <= baseZ + range; z++) {
                if (!world.isLoaded(x, z)) {
                    continue;
                }
                for (int y = baseY - 8; y <= baseY + 8; y++) {
                    if (found == xs.length) {
                        return;
                    }
                    if (isTunnel(world, x, y, z)) {
                        xs[found] = x;
                        ys[found] = y;
                        zs[found] = z;
                        found++;
                    }
                }
            }
        }
    }

    /** Whether the cell is a two-way tunnel cell, Meteor's isTunnel. */
    private boolean isTunnel(WorldView world, int x, int y, int z) {
        if (!walkIn(world, x, y, z)) {
            return false;
        }
        byte east = side(world, x + 1, y, z);
        byte west = side(world, x - 1, y, z);
        byte south = side(world, x, y, z + 1);
        byte north = side(world, x, y, z - 1);
        if (east == PART || west == PART || south == PART || north == PART) {
            return false;
        }
        return (east == WALK && west == WALK && south == FULL && north == FULL)
                || (east == FULL && west == FULL && south == WALK && north == WALK);
    }

    /** What one side of the cell is: walkable-in, fully walled, or part-blocked. */
    private byte side(WorldView world, int x, int y, int z) {
        if (walkIn(world, x, y, z)) {
            return WALK;
        }
        if (!walkThrough(world, x, y, z) && !walkThrough(world, x, y + 1, z)) {
            return FULL;
        }
        return PART;
    }

    /** Whether you can pass through the cell: air and the like, no wall, no liquid. */
    private boolean walkThrough(WorldView world, int x, int y, int z) {
        BlockStateView at = world.block(x, y, z);
        return !at.isSolid() && !at.isLiquid();
    }

    /** Whether the cell is walkable-in, Meteor's canWalkIn: exactly two cells of headroom. */
    private boolean walkIn(WorldView world, int x, int y, int z) {
        BlockStateView floor = world.block(x, y - 1, z);
        if (!floor.isSolid() || floor.isLiquid()) {
            return false;
        }
        return walkThrough(world, x, y, z) && walkThrough(world, x, y + 1, z) && !walkThrough(world, x, y + 2, z);
    }

    private void onWorld(WorldCanvas canvas) {
        MeteorGame game = meteor();
        if (game == null || game.self() == null) {
            return;
        }
        for (int i = 0; i < found; i++) {
            int x = xs[i];
            int y = ys[i];
            int z = zs[i];
            RenderUtils.box(canvas, x, y, z, x + 1, y + 1, z + 1, lineColor.get(), fillColor.get());
        }
    }
}
