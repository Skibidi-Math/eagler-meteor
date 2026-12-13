package meteorport.features.trail;

import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ColorSetting;
import incari.framework.setting.FloatSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.util.RenderUtils;

/**
 * Trail: leaves a fading trail behind the projectile you fired, Meteor's Trail bent to what the
 * facade can serve.
 *
 * <p>A ring buffer of points is filled on the tick: while a projectile is tracked, its position
 * is written one a tick (pausing while it hangs still, as Meteor's pause setting does), and the
 * world listener joins the points into line segments whose alpha fades out with age, so the
 * trail smokes away behind the arrow, pearl or snowball the way Meteor's particles do. When the
 * projectile dies or lands, the trail drains from its tail a point a tick.
 *
 * <p>Tracking picks the nearest projectile that appeared close to you recently: the entity view
 * carries no owner field, so "own" is a heuristic — a projectile the client just learned of
 * within acquire range is the one you threw. Known gaps against Meteor 1:1: Meteor spawns the
 * client's real particles ({@code mc.level.addParticle}) of the types you pick, behind the
 * player, not a projectile; the facade has no particle-spawning call and no owner read, so the
 * port draws a line trail instead and the particle-type list has no equivalent.
 */
public final class Trail extends MeteorModule {

    private static final int MAX_POINTS = 256;
    /** How recently a projectile must have appeared to count as the player's own throw. */
    private static final int OWN_TICKS = 60;

    /** The ring of points, three doubles a point. */
    private final double[] points = new double[MAX_POINTS * 3];

    private int head;
    private int count;
    private int trackedId = -1;

    private final IntSetting length =
            settings().integer("length", "Length", 8, MAX_POINTS, 128).describedAs("How many points the trail keeps.");
    private final FloatSetting range = settings()
            .decimal("acquire-range", "Acquire range", 0, 16, 0.5f, 8)
            .describedAs("How close a fresh projectile must appear to be taken as yours.");
    private final BooleanSetting pause = settings().bool("pause-when-stationary", "Pause when stationary", true);
    private final ColorSetting color = settings().add(new ColorSetting("color", "Color", 0xE1E1E1, true));

    public Trail() {
        super("trail", "Trail", "Leaves a fading trail behind the projectile you fire.", MeteorCategory.RENDER);
        tickEveryTick();
        on(Events.WORLD, this::onWorld);
    }

    @Override
    protected void onEnable() {
        count = 0;
        head = 0;
        trackedId = -1;
    }

    @Override
    protected void onDisable() {
        count = 0;
        trackedId = -1;
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null) {
            count = 0;
            trackedId = -1;
            return;
        }

        if (trackedId >= 0) {
            EntityView projectile = game.entity(trackedId);
            if (projectile == null || projectile.dead() || !projectile.isProjectile()) {
                trackedId = -1;
            }
        }
        if (trackedId < 0) {
            trackedId = acquire(game, self);
            if (trackedId >= 0) {
                head = 0;
                count = 0;
            }
        }

        if (trackedId >= 0) {
            EntityView projectile = game.entity(trackedId);
            double x = projectile.x();
            double y = projectile.y() + projectile.eyeHeight() * 0.5;
            double z = projectile.z();
            if (pause.get() && count > 0) {
                int last = (head - 1 + capacity()) % capacity();
                if (points[last * 3] == x && points[last * 3 + 1] == y && points[last * 3 + 2] == z) {
                    return;
                }
            }
            points[head * 3] = x;
            points[head * 3 + 1] = y;
            points[head * 3 + 2] = z;
            head = (head + 1) % capacity();
            if (count < capacity()) {
                count++;
            }
        } else if (count > 0) {
            // Nothing is flying: the trail drains from its tail, the way particles fade out.
            head = (head + 1) % capacity();
            count--;
        }
    }

    /** The nearest fresh projectile in acquire range, or -1. */
    private int acquire(MeteorGame game, SelfView self) {
        double best = range.get();
        EntityView nearest = null;
        for (EntityView entity : game.entities()) {
            if (!entity.isProjectile() || entity.dead() || entity.ageTicks() > OWN_TICKS) {
                continue;
            }
            double distance = entity.distanceTo(self.x(), self.y(), self.z());
            if (distance < best) {
                best = distance;
                nearest = entity;
            }
        }
        return nearest != null ? nearest.id() : -1;
    }

    /** The points the setting asks for, within the buffer's size. */
    private int capacity() {
        return Math.min(length.get(), MAX_POINTS);
    }

    private void onWorld(WorldCanvas canvas) {
        MeteorGame game = meteor();
        if (game == null || game.self() == null || count < 2) {
            return;
        }
        int cap = capacity();
        int start = (head - count + cap) % cap;
        double px = points[start * 3];
        double py = points[start * 3 + 1];
        double pz = points[start * 3 + 2];
        int rgb = color.get() & 0xFFFFFF;
        int baseAlpha = color.get() >>> 24;
        for (int i = 1; i < count; i++) {
            int at = (start + i) % cap;
            double x = points[at * 3];
            double y = points[at * 3 + 1];
            double z = points[at * 3 + 2];
            int fade = (i * baseAlpha) / count;
            RenderUtils.line(canvas, px, py, pz, x, y, z, RenderUtils.withAlpha(rgb, Math.max(8, fade)));
            px = x;
            py = y;
            pz = z;
        }
    }
}
