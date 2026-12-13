package meteorport.features.airjump;

import incari.framework.event.Events;
import incari.framework.event.MovementInput;
import incari.framework.setting.BooleanSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;

/**
 * AirJump: lets you jump again while in the air, Meteor's way.
 *
 * <p>A fresh press of the jump key mid-air jumps once from wherever you are; with {@code
 * maintain-level} on, holding the jump key keeps hopping on the same Y level, and each sneak press
 * lowers that level by one. The port watches the movement event for fresh presses (edge
 * detection), since the framework has no raw key-press event yet.
 *
 * <p>Known gap against Meteor 1:1: Freecam integration (no jumps while spectating through the
 * free camera) isn't ported - the port has no cross-module checks for it.
 */
public final class AirJump extends MeteorModule {

    private final BooleanSetting maintainLevel = settings()
            .bool("maintain-level", "Maintain level", false)
            .describedAs("Maintains your current Y level when holding the jump key.");

    private int level;
    private boolean jumpWasHeld;

    public AirJump() {
        super("air-jump", "Air Jump", "Lets you jump in the air.", MeteorCategory.MOVEMENT);
        tickEveryTick();
        on(Events.MOVEMENT, this::onMovementInput);
    }

    @Override
    protected void onEnable() {
        MeteorGame game = meteor();
        if (game != null && game.self() != null) {
            level = (int) Math.floor(game.self().y());
        }
        jumpWasHeld = false;
    }

    private void onMovementInput(MovementInput input) {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead() || self.onGround() || !self.openScreen().isEmpty()) {
            jumpWasHeld = input.jump();
            return;
        }

        if (input.jump() && !jumpWasHeld) {
            level = (int) Math.floor(self.y());
            self.jump();
        }
        if (input.sneakPresses() > 0) {
            level--;
        }
        jumpWasHeld = input.jump();
    }

    @Override
    protected void onTick() {
        if (!maintainLevel.get()) {
            return;
        }
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead() || self.onGround() || !jumpWasHeld) {
            return;
        }
        if ((int) Math.floor(self.y()) == level) {
            self.jump();
        }
    }
}
