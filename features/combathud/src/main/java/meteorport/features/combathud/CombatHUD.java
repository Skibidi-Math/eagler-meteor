package meteorport.features.combathud;

import incari.framework.hud.Anchor;
import incari.framework.hud.HudCanvas;
import incari.framework.hud.TextElement;
import incari.framework.hud.Tone;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.HitView;
import meteorport.game.SelfView;
import org.jspecify.annotations.Nullable;

/**
 * Combat HUD: shows your combat target's name, health and distance.
 *
 * <p>The target is the entity under your crosshair within the range (a fresh raycast on the
 * module's tick, Meteor's TargetUtils.get with LowestDistance), resolved against the entity
 * list; the element's text is rebuilt only when the name, health or distance it reports
 * changes. Health bars and enchantment lists from Meteor's element are a later step; the text
 * line carries the same facts.
 */
public final class CombatHUD extends MeteorModule {

    private final IntSetting range = settings().integer("range", "Range", 1, 32, 16)
            .describedAs("How far away a target still counts.");

    private String targetName = "";
    private int targetHealth;
    private int targetMaxHealth;
    private int targetDistance;
    private boolean hasTarget;

    // What the cached line was built from: rebuilt only when a fact changes (the HUD draws a few
    // dozen times a second; no per-frame allocation).
    private String cachedName;
    private int cachedHealth = -1;
    private int cachedMaxHealth = -1;
    private int cachedDistance = -1;
    private String cachedLine = "";

    public CombatHUD() {
        super("combathud", "Combat HUD", "Shows your combat target's health.", MeteorCategory.HUD);
        tickEveryTick();
        hud(new TargetLine());
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            hasTarget = false;
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead()) {
            hasTarget = false;
            return;
        }
        // Meteor tracks the nearest player in range, whatever the crosshair does.
        EntityView target = null;
        double best = range.get();
        for (EntityView entity : game.entities()) {
            if (!entity.isPlayer() || entity.dead()) {
                continue;
            }
            double d = entity.distanceTo(self.x(), self.y(), self.z());
            if (d <= best) {
                best = d;
                target = entity;
            }
        }
        if (target == null) {
            hasTarget = false;
            return;
        }
        targetName = target.name().isEmpty() ? target.type() : target.name();
        targetHealth = Math.round(target.health());
        targetMaxHealth = Math.round(target.maxHealth());
        targetDistance = (int) Math.round(target.distanceTo(self.x(), self.y(), self.z()));
        hasTarget = true;
    }

    private final class TargetLine extends TextElement {

        private TargetLine() {
            super("target", "Combat HUD", Anchor.TOP_LEFT, 2, 2);
        }

        @Override
        protected @Nullable String text(HudCanvas canvas) {
            if (canvas.editing() && !hasTarget) {
                return "Steve 10/20  4m";
            }
            if (!hasTarget) {
                return null;
            }
            if (!targetName.equals(cachedName)
                    || targetHealth != cachedHealth
                    || targetMaxHealth != cachedMaxHealth
                    || targetDistance != cachedDistance) {
                cachedName = targetName;
                cachedHealth = targetHealth;
                cachedMaxHealth = targetMaxHealth;
                cachedDistance = targetDistance;
                cachedLine = targetName + " " + targetHealth + "/" + targetMaxHealth + "  " + targetDistance + "m";
            }
            return cachedLine;
        }

        @Override
        protected @Nullable String widest() {
            return "MMMMMMMM 000/000  000m";
        }

        @Override
        protected Tone tone() {
            return hasTarget ? Tone.TEXT : Tone.MUTED;
        }
    }
}
