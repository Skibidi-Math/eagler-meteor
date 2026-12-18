package meteorport.features.esp;

import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.ColorSetting;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.util.RenderUtils;

/**
 * ESP: draws boxes around the entities you choose, through walls, Meteor's flagship visual.
 *
 * <p>The port iterates the client's entities every frame, filters them by the same group toggles
 * (players, animals, monsters, other living things) and a range, and draws each one's box on the
 * world canvas in its group's color. Distance fade dims the color as an entity comes within the
 * fade distance of the camera, as Meteor's fade-distance setting does. The shape mode maps onto
 * the canvas's edges-plus-fill drawing: Lines draws no fill, Sides draws no edges.
 *
 * <p>Known gaps against Meteor 1:1: the entity-type list becomes group toggles, the shader/glow
 * and 2D modes need render-pipeline hooks the facade doesn't offer, and the canvas takes whole
 * block corners so boxes sit on block edges rather than the entity's exact bounding box
 * (meteorport.util.RenderUtils rounds outward).
 */
public final class ESP extends MeteorModule {

    private enum ShapeMode {
        /** Edges and a translucent fill. */
        Both,
        /** Edges only. */
        Lines,
        /** Fill only. */
        Sides
    }

    private final FloatSetting range =
            settings().decimal("range", "Range", 0, 256, 1, 64).describedAs("How far away a drawn entity may be.");
    private final BooleanSetting players = settings().bool("players", "Players", true);
    private final BooleanSetting animals = settings().bool("animals", "Animals", false);
    private final BooleanSetting monsters = settings().bool("monsters", "Monsters", false);
    private final BooleanSetting others = settings().bool("others", "Other living things", false);
    private final ChoiceSetting<ShapeMode> shape = settings()
            .choice("shape-mode", "Shape mode", ShapeMode.values(), ShapeMode.Both, mode -> switch (mode) {
                case Both -> "Both";
                case Lines -> "Lines";
                case Sides -> "Sides";
            });
    private final FloatSetting fillOpacity = settings().decimal("fill-opacity", "Fill opacity", 0, 1, 0.05f, 0.3f);
    private final FloatSetting fadeDistance = settings()
            .decimal("fade-distance", "Fade distance", 0, 12, 0.5f, 3)
            .describedAs("The distance from the camera where the color begins to fade.");

    private final ColorSetting playersColor =
            settings().add(new ColorSetting("players-color", "Players", 0xFFFFFFFF, true));
    private final ColorSetting animalsColor =
            settings().add(new ColorSetting("animals-color", "Animals", 0x19FF19, true));
    private final ColorSetting monstersColor =
            settings().add(new ColorSetting("monsters-color", "Monsters", 0xFF1919, true));
    private final ColorSetting othersColor = settings().add(new ColorSetting("others-color", "Other", 0xAFAFAF, true));

    public ESP() {
        super("esp", "ESP", "Draws boxes around entities, through walls.", MeteorCategory.RENDER);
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
        double maxRange = range.get();
        double fade = fadeDistance.get();
        boolean lines = shape.get() != ShapeMode.Sides;
        boolean fill = shape.get() != ShapeMode.Lines;
        float opacity = fill ? fillOpacity.get() : 0;

        for (EntityView entity : game.entities()) {
            if (entity.dead() || isSelf(entity, self)) {
                continue;
            }
            double distance = entity.distanceTo(self.x(), self.y(), self.z());
            if (distance > maxRange) {
                continue;
            }
            int rgb = groupColor(entity);
            if (rgb < 0) {
                continue;
            }
            int alpha = alpha(distance, fade);
            if (alpha == 0) {
                continue;
            }
            int argb = RenderUtils.withAlpha(rgb, alpha);
            int fillArgb = fill && opacity > 0 ? RenderUtils.withAlpha(rgb, (int) (alpha * opacity)) : 0;
            RenderUtils.entityBox(canvas, entity, lines ? argb : 0, fillArgb);
        }
    }

    /** The group's color, or -1 when the entity is in no drawn group. */
    private int groupColor(EntityView entity) {
        if (entity.isPlayer()) {
            return players.get() ? playersColor.get() : -1;
        }
        if (entity.isHostile()) {
            return monsters.get() ? monstersColor.get() : -1;
        }
        if (entity.isPassive()) {
            return animals.get() ? animalsColor.get() : -1;
        }
        return others.get() ? othersColor.get() : -1;
    }

    /** The alpha for an entity this far from the camera: faded within the fade distance. */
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
