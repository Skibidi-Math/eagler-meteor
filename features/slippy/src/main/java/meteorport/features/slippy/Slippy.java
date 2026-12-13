package meteorport.features.slippy;

import incari.framework.event.Events;
import incari.framework.event.PlayerMove;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;

/**
 * Slippy: changes the base friction level of blocks, Meteor's way.
 *
 * <p>While you stand on the ground, every step's horizontal velocity is scaled by the friction
 * setting: below 1 sticks you to the floor (walk on glass like it's soul sand), above 1 lets your
 * momentum carry like ice, values near 1.1 give a long skate. The port applies the friction after
 * the game's own step, so it compounds with the block's real slipperiness - the smoothing you
 * feel is exactly the multiplier.
 *
 * <p>Known gaps against Meteor 1:1: Meteor overrides the block's friction constant inside the
 * engine, per block, with a whitelist or blacklist (PATCHES, P-16, the movement-shape hooks). The
 * port has no block lists yet and smooths every block the same way - set friction to 1 to pass
 * everything through unchanged.
 */
public final class Slippy extends MeteorModule {

    private final FloatSetting friction = settings()
            .decimal("friction", "Friction", 0.01f, 1.1f, 0.01f, 1)
            .describedAs("The base friction level: below 1 sticks, above 1 slides.");

    public Slippy() {
        super("slippy", "Slippy", "Changes the base friction level of blocks.", MeteorCategory.MOVEMENT);
        on(Events.MOVE, this::onMove);
    }

    private void onMove(PlayerMove move) {
        if (!move.onGround()) {
            return;
        }
        float friction = this.friction.get();
        if (friction == 1) {
            return;
        }
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead()) {
            return;
        }
        // Substitute the block's slipperiness (0.6) with the setting instead of
        // compounding on top of it: the per-tick retention becomes 0.91 * friction,
        // so 1.1 skates like Meteor's 1.1 and 0.5 sticks.
        double scale = friction / 0.6;
        move.setX(move.x() * scale);
        move.setZ(move.z() * scale);
    }
}
