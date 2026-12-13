package meteorport.features.highjump;

import incari.framework.event.Events;
import incari.framework.event.PlayerMove;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;

/**
 * HighJump: makes you jump higher than normal, Meteor's way.
 *
 * <p>Your jump's upward velocity is multiplied by the setting: 2 jumps roughly twice as high, 0.5
 * turns your hops into flutters. The port catches the jump on the first physics step that leaves
 * the ground with a strong upward velocity (the vanilla jump impulse) and scales it there - the
 * same point in the engine Meteor's jump-multiplier event fires at.
 *
 * <p>Known gap against Meteor 1:1: Meteor multiplies the jump the moment the engine builds it,
 * so it also covers jumps made while riding or by status effects; the port sees only the player's
 * own first airborne step, which covers normal jumping - the case the module exists for.
 */
public final class HighJump extends MeteorModule {

    private final FloatSetting multiplier = settings()
            .decimal("jump-multiplier", "Jump multiplier", 0, 5, 0.1f, 1)
            .describedAs("Jump height multiplier.");

    private boolean wasOnGround = true;

    public HighJump() {
        super("high-jump", "High Jump", "Makes you jump higher than normal.", MeteorCategory.MOVEMENT);
        on(Events.MOVE, this::onMove);
    }

    private void onMove(PlayerMove move) {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead()) {
            wasOnGround = true;
            return;
        }

        boolean onGround = move.onGround();
        if (!onGround && wasOnGround && move.y() > 0.3) {
            move.setY(move.y() * multiplier.get());
        }
        wasOnGround = onGround;
    }

    @Override
    protected void onEnable() {
        wasOnGround = true;
    }
}
