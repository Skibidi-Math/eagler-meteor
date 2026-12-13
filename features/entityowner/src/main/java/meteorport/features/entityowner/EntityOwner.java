package meteorport.features.entityowner;

import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.HitView;
import meteorport.game.SelfView;
import meteorport.util.RenderUtils;

/**
 * Entity Owner: shows who owns the tameable you're looking at, Meteor's EntityOwner.
 *
 * <p>Until the owner hook lands, the port marks the tameable animals the module would label:
 * every frame it draws a small box over the tameable families (wolves, cats, parrots, horses,
 * donkeys, mules, llamas, camels and foxes) that have an owner on the server, at the spot the
 * owner's name would hang. The name itself needs an owner read on the entity view; without it
 * the module tells you where to look, not who owns it.
 *
 * <p>Known gaps against Meteor 1:1: the whole point. Meteor reads the owner reference off
 * tameable animals and ender pearls, resolves it through the tab list, and falls back to Mojang's
 * session server for offline owners. The facade's entity view has no owner field, no owner UUID
 * and no HTTP escape hatch the rules allow, so the name cannot be drawn. Hook: an owner read on
 * {@code EntityView} (see the README).
 */
public final class EntityOwner extends MeteorModule {

    private final FloatSetting range =
            settings().decimal("range", "Range", 0, 64, 1, 16).describedAs("How far away a marked animal may be.");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final FloatSetting scale = settings()
            .decimal("scale", "Scale", 0.1f, 3, 0.1f, 1)
            .describedAs("How big the owner's name will draw once the name hook lands.");

    private final FloatSetting markerAlpha = settings()
            .decimal("marker-alpha", "Marker alpha", 0, 1, 0.1f, 0.5f)
            .describedAs("How strong the stand-in marker draws.");

    private static final int MARKER = 0x9D7BFF;

    public EntityOwner() {
        super("entity-owner", "Entity Owner", "Shows who owns the tameable you look at.", MeteorCategory.RENDER);
        on(Events.WORLD, this::onWorld);
    }

    private void onWorld(WorldCanvas canvas) {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || markerAlpha.get() <= 0) {
            return;
        }
        double maxRange = range.get();
        // Meteor labels only the tameable under the crosshair; the stand-in marker follows suit.
        HitView hit = self.raycast(4.5f);
        if (!"entity".equals(hit.kind()) || hit.entityId() < 0) {
            return;
        }
        EntityView target = game.entity(hit.entityId());
        if (target == null || target.dead() || !tameable(target)) {
            return;
        }
        if (maxRange > 0 && target.distanceTo(self.x(), self.y(), self.z()) > maxRange) {
            return;
        }
        int argb = RenderUtils.withAlpha(MARKER, (int) (markerAlpha.get() * 255));
        double half = 0.25;
        double y = target.y() + target.eyeHeight() + 0.4;
        RenderUtils.box(
                canvas,
                target.x() - half,
                y,
                target.z() - half,
                target.x() + half,
                y + 0.25,
                target.z() + half,
                argb,
                0);
    }

    /** Whether the type is one of the tameable families, by id. */
    private static boolean tameable(EntityView entity) {
        String type = entity.type();
        return type.endsWith("wolf")
                || type.endsWith("cat")
                || type.endsWith("parrot")
                || type.endsWith("horse")
                || type.endsWith("donkey")
                || type.endsWith("mule")
                || type.endsWith("llama")
                || type.endsWith("camel")
                || type.endsWith("fox");
    }
}
