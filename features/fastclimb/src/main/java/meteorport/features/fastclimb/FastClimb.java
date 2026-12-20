package meteorport.features.fastclimb;

import incari.framework.event.Events;
import incari.framework.event.MovementInput;
import incari.framework.event.PlayerMove;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;

/**
 * FastClimb: allows you to climb faster, Meteor's way.
 *
 * <p>While you climb (a ladder or vine) and push into it, the step's upward velocity is pinned to
 * the climb speed, so you go up at a steady pace of your choosing instead of the vanilla ~0.118
 * per tick. Powder snow walking counts as climbing when you can walk on it - the port keeps the
 * ladder and vine half, which the facade's climbing flag covers.
 *
 * <p>Known gap against Meteor 1:1: Timer mode speeds the whole game up while climbing and needs
 * the tick-rate hook (PATCHES, P-13); the setting is there and does nothing until it lands. The
 * climb-intent check uses the movement keys and the climbing flag; Meteor reads the engine's
 * horizontal-collision and jumping flags (P-17), so very close calls (standing still while
 * colliding with the ladder) don't trigger here.
 */
public final class FastClimb extends MeteorModule {

    private final BooleanSetting timerMode = settings()
            .bool("timer-mode", "Timer mode", false)
            .describedAs("Uses Timer to speed the game up instead (needs the tick-rate hook, P-13).");
    private final FloatSetting speed = settings()
            .decimal("climb-speed", "Climb speed", 0, 1, 0.005f, 0.2872f)
            .describedAs("Your climb speed, blocks per tick.");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final FloatSetting timer = settings()
            .decimal("timer", "Timer", 1, 3, 0.01f, 1.436f)
            .describedAs("The Timer value while climbing (needs the tick-rate hook, P-13).");

    private boolean pushing;

    public FastClimb() {
        super("fast-climb", "Fast Climb", "Allows you to climb faster.", MeteorCategory.MOVEMENT);
        on(Events.MOVE, this::onMove);
        on(Events.MOVEMENT, this::onMovementInput);
    }

    private void onMovementInput(MovementInput input) {
        pushing = input.forward() || input.backward() || input.left() || input.right() || input.jump();
    }

    private void onMove(PlayerMove move) {
        if (timerMode.get()) {
            return; // needs the tick-rate hook (P-13)
        }
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead() || !self.climbing() || !pushing) {
            return;
        }
        if (move.y() < speed.get()) {
            move.setY(speed.get());
        }
    }
}
