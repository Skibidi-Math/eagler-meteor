package meteorport.features.tracers;

import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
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
 * Tracers: draws lines from the camera to the entities you choose, Meteor's Tracers.
 *
 * <p>Every frame the port walks the client's entities, filters them by group toggles, a maximum
 * distance and invisibility, and draws a line from the camera to each one's body (or feet, or
 * head) through the world canvas's {@code line}. The stem setting adds the vertical line through
 * the entity the way Meteor's does. Distance fade dims lines as their entity goes away, standing
 * in for Meteor's distance colors.
 *
 * <p>Known gaps against Meteor 1:1: the entity-type list becomes group toggles, the offscreen
 * indicator style needs a screen-space pass over projections (the facade's overlay event could
 * carry it later), and {@code WorldCanvas.line} fails loudly until the adapter takes it, so the
 * module throws nothing only where the adapter has caught up. Each line goes to the entity's
 * center point; the exact per-target offsets of Meteor's Target setting are folded into one
 * body point.
 */
public final class Tracers extends MeteorModule {

    private enum Target {
        /** The middle of the entity's body. */
        Body,
        /** The top of the entity's box. */
        Head,
        /** The entity's feet. */
        Feet
    }

    private final IntSetting maxDistance = settings()
            .integer("max-distance", "Max distance", 0, 256, 128)
            .describedAs("How far away a traced entity may be.");
    private final BooleanSetting players = settings().bool("players", "Players", true);
    private final BooleanSetting animals = settings().bool("animals", "Animals", false);
    private final BooleanSetting monsters = settings().bool("monsters", "Monsters", true);
    private final BooleanSetting others = settings().bool("others", "Other living things", false);
    private final BooleanSetting showInvisible = settings().bool("show-invisible", "Show invisible", true);
    private final BooleanSetting stem = settings()
            .bool("stem", "Stem", true)
            .describedAs("Draws a line through the entity's middle, feet to head.");
    private final ChoiceSetting<Target> target = settings()
            .choice("target", "Target", Target.values(), Target.Body, mode -> switch (mode) {
                case Body -> "Body";
                case Head -> "Head";
                case Feet -> "Feet";
            });
    private final FloatSetting fadeDistance = settings()
            .decimal("fade-distance", "Fade distance", 0, 128, 1, 64)
            .describedAs("Where the line's color begins to fade with distance.");

    private final ColorSetting playersColor =
            settings().add(new ColorSetting("players-color", "Players", 0x7FCDCDCD, true));
    private final ColorSetting animalsColor =
            settings().add(new ColorSetting("animals-color", "Animals", 0x7F91FF91, true));
    private final ColorSetting monstersColor =
            settings().add(new ColorSetting("monsters-color", "Monsters", 0x7FFF9191, true));
    private final ColorSetting othersColor =
            settings().add(new ColorSetting("others-color", "Other", 0x7F919191, true));

    public Tracers() {
        super("tracers", "Tracers", "Draws tracer lines to the entities you choose.", MeteorCategory.RENDER);
        on(Events.WORLD, this::onWorld);
    }

    private void onWorld(WorldCanvas canvas) {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null) {
            return;
        }
        int max = maxDistance.get();
        double fade = fadeDistance.get();

        for (EntityView entity : game.entities()) {
            if (entity.dead() || isSelf(entity, self) || (!showInvisible.get() && entity.invisible())) {
                continue;
            }
            double distance = entity.distanceTo(self.x(), self.y(), self.z());
            if ((max > 0 && distance > max) || !drawn(entity)) {
                continue;
            }
            int alpha = alpha(distance, fade);
            if (alpha == 0) {
                continue;
            }
            int argb = RenderUtils.withAlpha(groupColor(entity), alpha);
            double x = entity.x();
            double y = aimY(entity);
            double z = entity.z();
            RenderUtils.line(canvas, canvas.cameraX(), canvas.cameraY(), canvas.cameraZ(), x, y, z, argb);
            if (stem.get()) {
                RenderUtils.line(canvas, x, entity.y(), z, x, entity.y() + entity.eyeHeight(), z, argb);
            }
        }
    }

    private boolean drawn(EntityView entity) {
        if (entity.isPlayer()) {
            return players.get();
        }
        if (entity.isHostile()) {
            return monsters.get();
        }
        if (entity.isPassive()) {
            return animals.get();
        }
        return others.get();
    }

    private int groupColor(EntityView entity) {
        if (entity.isPlayer()) {
            return playersColor.get();
        }
        if (entity.isHostile()) {
            return monstersColor.get();
        }
        if (entity.isPassive()) {
            return animalsColor.get();
        }
        return othersColor.get();
    }

    /** The y the tracer aims at, from the Target setting. */
    private double aimY(EntityView entity) {
        double height = entity.eyeHeight();
        return switch (target.get()) {
            case Head -> entity.y() + height;
            case Body -> entity.y() + height * 0.5;
            case Feet -> entity.y();
        };
    }

    private int alpha(double distance, double fade) {
        if (fade <= 0 || distance >= fade) {
            return 255;
        }
        int alpha = (int) (distance / fade * 255);
        return alpha < 16 ? 0 : alpha;
    }

    /** Whether the entity is the local player's own body the client still lists. */
    private static boolean isSelf(EntityView entity, SelfView self) {
        return entity.isPlayer()
                && Math.abs(entity.x() - self.x()) < 0.01
                && Math.abs(entity.y() - self.y()) < 0.01
                && Math.abs(entity.z() - self.z()) < 0.01;
    }
}
