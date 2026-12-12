package meteorport.features.autojump;

import incari.framework.event.Events;
import incari.framework.event.MovementInput;
import incari.framework.event.PlayerMove;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;

/**
 * AutoJump: automatically jumps, Meteor's way.
 *
 * <p>While you stand on the ground and aren't sneaking, Jump mode presses the jump for you every
 * tick and LowHop instead lifts the step's vertical velocity to the configured height, giving a
 * shallow endless hop. {@code jump-if} narrows it to when you sprint or to when any movement key
 * is held.
 *
 * <p>The port reads the movement keys through the movement event, so the conditions match Meteor's
 * input flags. No known behavior gaps; LowHop's velocity is applied on the physics step (Meteor
 * writes the same value into the player's motion).
 */
public final class AutoJump extends MeteorModule {

    private enum Mode {
        /** A full jump every tick you qualify. */
        Jump,
        /** A shallow hop: the step's upward velocity is set instead. */
        LowHop
    }

    private enum JumpWhen {
        /** Only while sprinting and moving. */
        Sprinting,
        /** Only while a movement key is held. */
        Walking,
        /** Always. */
        Always
    }

    private final ChoiceSetting<Mode> mode = settings().choice(
            "mode", "Mode", Mode.values(), Mode.Jump, value -> switch (value) {
                case Jump -> "Jump";
                case LowHop -> "Low hop";
            });
    private final ChoiceSetting<JumpWhen> jumpIf = settings().choice(
            "jump-if", "Jump if", JumpWhen.values(), JumpWhen.Always, value -> switch (value) {
                case Sprinting -> "Sprinting";
                case Walking -> "Walking";
                case Always -> "Always";
            });
    private final FloatSetting velocityHeight = settings().decimal("velocity-height", "Velocity height", 0, 2, 0.05f, 0.25f)
            .describedAs("How high LowHop's hop lifts you.");

    private boolean moving;

    public AutoJump() {
        super("auto-jump", "Auto Jump", "Automatically jumps.", MeteorCategory.MOVEMENT);
        tickEveryTick();
        on(Events.MOVE, this::onMove);
        on(Events.MOVEMENT, this::onMovementInput);
    }

    private void onMovementInput(MovementInput input) {
        moving = input.forward() || input.backward() || input.left() || input.right();
    }

    private boolean shouldJump(MeteorGame game, SelfView self) {
        return switch (jumpIf.get()) {
            case Sprinting -> self.sprinting() && moving;
            case Walking -> moving;
            case Always -> true;
        };
    }

    @Override
    protected void onTick() {
        if (mode.get() != Mode.Jump) {
            return;
        }
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead() || !self.onGround() || self.sneaking() || !shouldJump(game, self)) {
            return;
        }
        self.jump();
    }

    private void onMove(PlayerMove move) {
        if (mode.get() != Mode.LowHop) {
            return;
        }
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead() || !move.onGround() || self.sneaking() || !shouldJump(game, self)) {
            return;
        }
        move.setY(velocityHeight.get());
    }
}
