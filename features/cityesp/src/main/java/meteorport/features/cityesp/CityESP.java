package meteorport.features.cityesp;

import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.ColorSetting;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.RenderUtils;

/**
 * City ESP: marks the block to break to city the nearest player, Meteor's CityESP.
 *
 * <p>Once a tick the port finds the nearest player within range (Meteor takes the interaction
 * range plus two), then checks the four blocks beside their feet for one that blasts won't break:
 * obsidian, crying obsidian, netherite block, respawn anchor or ancient debris. The nearest such
 * block to you is the city block, drawn as a box until the target or the block goes away.
 *
 * <p>Known gaps against Meteor 1:1: Meteor's sort-priority choice (lowest distance versus
 * lowest health) is folded into nearest-first, since the port's target lists are already ordered
 * that way; the target group toggles of the other ESP modules apply to players only here, as
 * Meteor targets players alone.
 */
public final class CityESP extends MeteorModule {

    private final FloatSetting range =
            settings().decimal("range", "Range", 0, 16, 0.5f, 6).describedAs("How far the target player may be.");
    private final ColorSetting fillColor = settings().add(new ColorSetting("fill-color", "Fill", 0xE10000, true));
    private final ColorSetting lineColor = settings().add(new ColorSetting("line-color", "Lines", 0xE10000, true));

    /** The city block of this tick, or -1 when there is none. */
    private int targetX = Integer.MIN_VALUE;

    private int targetY;
    private int targetZ;

    public CityESP() {
        super("city-esp", "City ESP", "Marks the block that cities the nearest player.", MeteorCategory.RENDER);
        tickEveryTick();
        on(Events.WORLD, this::onWorld);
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
            targetX = Integer.MIN_VALUE;
            return;
        }

        targetX = Integer.MIN_VALUE;
        double reach = range.get() + 2;
        EntityView best = null;
        double bestDistance = reach;
        for (EntityView entity : game.entities()) {
            if (entity.dead() || !entity.isPlayer() || entity.health() <= 0) {
                continue;
            }
            double distance = entity.distanceTo(self.x(), self.y(), self.z());
            if (distance < bestDistance) {
                bestDistance = distance;
                best = entity;
            }
        }
        if (best == null) {
            return;
        }

        int bx = (int) Math.floor(best.x());
        int by = (int) Math.floor(best.y());
        int bz = (int) Math.floor(best.z());
        double bestBlockDistance = 36;
        int[] dx = {bx - 1, bx + 1, bx, bx};
        int[] dz = {bz, bz, bz - 1, bz + 1};
        for (int i = 0; i < 4; i++) {
            if (!unbreakable(world.block(dx[i], by, dz[i]).id())) {
                continue;
            }
            double distance = square(dx[i] + 0.5 - self.x(), by + 0.5 - self.y(), dz[i] + 0.5 - self.z());
            if (distance < bestBlockDistance) {
                bestBlockDistance = distance;
                targetX = dx[i];
                targetY = by;
                targetZ = dz[i];
            }
        }
    }

    /** Whether the block id is one Meteor's city blocks hold against blasts. */
    private static boolean unbreakable(String id) {
        return id.endsWith("obsidian")
                || id.endsWith("crying_obsidian")
                || id.endsWith("netherite_block")
                || id.endsWith("respawn_anchor")
                || id.endsWith("ancient_debris");
    }

    private static double square(double x, double y, double z) {
        return x * x + y * y + z * z;
    }

    private void onWorld(WorldCanvas canvas) {
        MeteorGame game = meteor();
        if (game == null || game.self() == null || targetX == Integer.MIN_VALUE) {
            return;
        }
        RenderUtils.box(
                canvas,
                targetX,
                targetY,
                targetZ,
                targetX + 1,
                targetY + 1,
                targetZ + 1,
                lineColor.get(),
                fillColor.get());
    }
}
