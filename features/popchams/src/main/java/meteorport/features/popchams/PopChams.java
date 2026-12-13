package meteorport.features.popchams;

import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ColorSetting;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.util.RenderUtils;

/**
 * Pop Chams: draws a ghost where a player popped a totem, Meteor's PopChams.
 *
 * <p>The entity-event packet that says "this player's totem fired" can't be read through the
 * facade, so the port notices the pop the way it shows up in the world: a player whose health
 * collapses to almost nothing and comes back within a few ticks, without having died. Each pop
 * leaves a ghost in a small fixed list; the world listener draws each ghost's box, rising and
 * shrinking over the render time, fading out when the fade-out setting is on, and dropping it
 * when the time is up.
 *
 * <p>Known gaps against Meteor 1:1: Meteor renders the player's whole model as a wireframe ghost
 * (its fake-player renderer) and keys ghosts by UUID from the raw entity-event packet; the port
 * draws the entity's box (the canvas takes whole block corners) and the detection is a heuristic
 * that a respawn after death or a totem held at low health can confuse. Hook: the entity-event
 * payload on {@code PacketEvent} (see the README).
 */
public final class PopChams extends MeteorModule {

    private static final int MAX_GHOSTS = 16;

    private final double[] gx = new double[MAX_GHOSTS];
    private final double[] gy = new double[MAX_GHOSTS];
    private final double[] gz = new double[MAX_GHOSTS];
    private final String[] names = new String[MAX_GHOSTS];
    private final long[] born = new long[MAX_GHOSTS];
    private int count;

    /** Each player's health last tick, keyed by id, for the pop heuristic. */
    private final java.util.HashMap<Integer, Float> lastHealth = new java.util.HashMap<>();

    private final BooleanSetting onlyOne =
            settings().bool("only-one", "Only one", false).describedAs("Keeps one ghost per player, the newest.");
    private final FloatSetting renderTime = settings()
            .decimal("render-time", "Render time", 0.1f, 6, 0.1f, 1)
            .describedAs("How long a ghost lasts, in seconds.");
    private final FloatSetting yModifier = settings()
            .decimal("y-modifier", "Y modifier", -4, 4, 0.1f, 0.75f)
            .describedAs("How far the ghost rises a second.");
    private final FloatSetting scaleModifier = settings()
            .decimal("scale-modifier", "Scale modifier", -4, 4, 0.1f, -0.25f)
            .describedAs("How fast the ghost shrinks a second.");
    private final BooleanSetting fadeOut = settings().bool("fade-out", "Fade out", true);
    private final ColorSetting fillColor = settings().add(new ColorSetting("fill-color", "Fill", 0xFFFFFF, true));
    private final ColorSetting lineColor = settings().add(new ColorSetting("line-color", "Lines", 0xFFFFFF, true));

    public PopChams() {
        super("pop-chams", "Pop Chams", "Draws a ghost where a player pops a totem.", MeteorCategory.RENDER);
        tickEveryTick();
        on(Events.WORLD, this::onWorld);
    }

    @Override
    protected void onEnable() {
        count = 0;
        lastHealth.clear();
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null) {
            lastHealth.clear();
            return;
        }
        long now = game.millis();
        for (EntityView entity : game.entities()) {
            if (!entity.isPlayer() || entity.dead() || isSelf(entity, self)) {
                continue;
            }
            Float last = lastHealth.put(entity.id(), entity.health());
            if (last == null || last > 0.5f || entity.health() <= 0.5f) {
                continue;
            }
            pop(now, entity);
        }
    }

    /** Records a pop for the player at their position. */
    private void pop(long now, EntityView entity) {
        if (onlyOne.get()) {
            for (int i = count - 1; i >= 0; i--) {
                if (names[i].equals(entity.name())) {
                    remove(i);
                }
            }
        }
        if (count == MAX_GHOSTS) {
            remove(0);
        }
        gx[count] = entity.x();
        gy[count] = entity.y();
        gz[count] = entity.z();
        names[count] = entity.name();
        born[count] = now;
        count++;
    }

    private void remove(int index) {
        for (int at = index; at < count - 1; at++) {
            gx[at] = gx[at + 1];
            gy[at] = gy[at + 1];
            gz[at] = gz[at + 1];
            names[at] = names[at + 1];
            born[at] = born[at + 1];
        }
        names[count - 1] = null;
        count--;
    }

    private void onWorld(WorldCanvas canvas) {
        MeteorGame game = meteor();
        if (game == null || game.self() == null) {
            return;
        }
        long now = game.millis();
        for (int i = count - 1; i >= 0; i--) {
            float age = (now - born[i]) / 1000f;
            if (age >= renderTime.get()) {
                remove(i);
                continue;
            }
            float share = age / renderTime.get();
            float half = Math.max(0.1f, 0.3f + scaleModifier.get() * age);
            double y = gy[i] + yModifier.get() * age;
            int alpha = fadeOut.get() ? (int) (255 * (1 - share)) : 255;
            int fill = RenderUtils.withAlpha(fillColor.get() & 0xFFFFFF, alpha / 4);
            RenderUtils.box(
                    canvas,
                    gx[i] - half,
                    y,
                    gz[i] - half,
                    gx[i] + half,
                    y + half * 2,
                    gz[i] + half,
                    RenderUtils.withAlpha(lineColor.get() & 0xFFFFFF, alpha),
                    fill);
        }
    }

    /** Whether the entity is the local player's own body the client still lists. */
    private static boolean isSelf(EntityView entity, SelfView self) {
        return Math.abs(entity.x() - self.x()) < 0.01
                && Math.abs(entity.y() - self.y()) < 0.01
                && Math.abs(entity.z() - self.z()) < 0.01;
    }
}
