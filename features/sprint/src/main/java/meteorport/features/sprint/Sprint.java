package meteorport.features.sprint;

import incari.framework.event.Events;
import incari.framework.event.MovementInput;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;

/**
 * Sprint: automatically sprints, Meteor's way.
 *
 * <p>Every tick the sprint key is pressed for you when you qualify. Strict mode keeps Meteor's
 * vanilla rules: you must be pushing forward, have food to burn and not be stuck on a wall. Rage
 * mode sprints on any movement key, optionally even standing still ({@code perma-sprint}), and
 * {@code unsprint-in-water} leaves swimming alone. The food check runs through the facade's food
 * value; screens open (chat, chests) leave the sprint key to you, as Meteor defers to GUI Move.
 *
 * <p>Known gaps against Meteor 1:1: {@code keep-sprint} and {@code unsprint-on-hit} send sprint
 * command packets around attacks, which needs the pre-attack hook and packet construction
 * (PATCHES, P-08 and P-08) - their settings are kept and inert. The strict-mode wall check uses
 * no collision flag (P-17), and riding rules don't apply (no vehicle surface yet, P-15).
 */
public final class Sprint extends MeteorModule {

    private enum Mode {
        /** Vanilla sprint rules: forward, food, not stuck. */
        Strict,
        /** Sprint whenever anything moves you, even sideways or still. */
        Rage
    }

    private final ChoiceSetting<Mode> mode = settings()
            .choice("sprint-mode", "Sprint mode", Mode.values(), Mode.Strict, value -> switch (value) {
                case Strict -> "Strict";
                case Rage -> "Rage";
            });

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting keepSprint = settings()
            .bool("keep-sprint", "Keep sprint", false)
            .describedAs("Keeps sprinting after attacking (needs the pre-attack hook, P-08).");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting unsprintOnHit = settings()
            .bool("unsprint-on-hit", "Unsprint on hit", false)
            .describedAs("Stops sprinting before attacks, for crits and sweeps (needs P-08).");

    private final BooleanSetting unsprintInWater = settings()
            .bool("unsprint-in-water", "Unsprint in water", true)
            .describedAs("Stops sprinting when in water.");
    private final BooleanSetting permaSprint = settings()
            .bool("sprint-while-stationary", "Sprint while stationary", false)
            .describedAs("Sprints even when not moving.");

    private boolean forward;
    private boolean backward;
    private boolean left;
    private boolean right;

    public Sprint() {
        super("sprint", "Sprint", "Automatically sprints.", MeteorCategory.MOVEMENT);
        on(Events.MOVEMENT, this::onMovementInput);
    }

    private void onMovementInput(MovementInput input) {
        forward = input.forward();
        backward = input.backward();
        left = input.left();
        right = input.right();

        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead()) {
            return;
        }
        if (unsprintInWater.get() && self.touchingWater()) {
            return;
        }
        if (!self.openScreen().isEmpty()) {
            return;
        }
        input.setSprint(shouldSprint(self));
    }

    private boolean shouldSprint(SelfView self) {
        boolean hasFood = self.food() > 6 || "creative".equals(self.gameMode());
        if (mode.get() == Mode.Rage) {
            boolean moving = forward || backward || left || right;
            return (moving || permaSprint.get()) && hasFood;
        }
        return forward && hasFood;
    }
}
