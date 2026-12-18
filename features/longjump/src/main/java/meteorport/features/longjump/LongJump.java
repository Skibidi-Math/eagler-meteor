package meteorport.features.longjump;

import incari.framework.event.Events;
import incari.framework.event.MovementInput;
import incari.framework.event.PacketEvent;
import incari.framework.event.PlayerMove;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;

/**
 * LongJump: allows you to jump further than normal, Meteor's way.
 *
 * <p>Vanilla mode waits for the jump's sprint-boost tick (the step whose vertical velocity is the
 * engine's 0.3332 jump value) and replaces the horizontal motion with a flat boost in your
 * movement direction. Burst mode builds up a run: the first step multiplies your speed, the jump
 * lifts you to the classic 0.42, and the following steps decay the speed back toward the walking
 * pace, then it turns itself off after the jump. A server teleport (a rubberband) turns it off.
 *
 * <p>Known gaps against Meteor 1:1: Glide mode's per-tick motion tables ride on engine internals
 * the facade doesn't mirror, so it isn't shipped (Vanilla and Burst cover the module's use).
 * The timer setting needs the tick-rate hook (PATCHES, P-13). Speed-effect multipliers and the
 * engine's collision nudges are folded into flat paces, and strafing during the boost follows
 * your keys rather than Meteor's exact input algebra.
 */
public final class LongJump extends MeteorModule {

    private enum JumpMode {
        /** Boost the sprint-jump tick. */
        Vanilla,
        /** A staged speed run into the jump. */
        Burst
    }

    /** The engine's vertical velocity on the sprint-jump tick, the boost's trigger. */
    private static final double SPRINT_JUMP_Y = 0.33319999363422365;

    private static final double WALK_SPEED = 0.2873;

    private final ChoiceSetting<JumpMode> jumpMode = settings()
            .choice("mode", "Mode", JumpMode.values(), JumpMode.Vanilla, value -> switch (value) {
                case Vanilla -> "Vanilla";
                case Burst -> "Burst";
            });
    private final FloatSetting vanillaBoostFactor = settings()
            .decimal("vanilla-boost-factor", "Vanilla boost factor", 0, 5, 0.01f, 1.261f)
            .describedAs("How much the jump is boosted.");
    private final FloatSetting burstInitialSpeed = settings()
            .decimal("burst-initial-speed", "Burst initial speed", 0, 20, 0.1f, 6)
            .describedAs("The initial speed of the runup, times the walking pace.");
    private final FloatSetting burstBoostFactor = settings()
            .decimal("burst-boost-factor", "Burst boost factor", 0, 20, 0.01f, 2.149f)
            .describedAs("How much the jump step is boosted.");
    private final BooleanSetting onlyOnGround = settings()
            .bool("only-on-ground", "Only on ground", true)
            .describedAs("Only starts the runup while you stand on the ground.");
    private final BooleanSetting onJump = settings()
            .bool("on-jump", "On jump", false)
            .describedAs("Waits for your own jump press before the runup starts.");
    private final BooleanSetting autoDisable =
            settings().bool("auto-disable", "Auto disable", true).describedAs("Turns the module off after the jump.");
    private final BooleanSetting disableOnRubberband = settings()
            .bool("disable-on-rubberband", "Disable on rubberband", true)
            .describedAs("Turns the module off when the server teleports you back.");

    private int stage;
    private boolean jumping;
    private boolean forward;
    private boolean backward;
    private boolean left;
    private boolean right;
    private boolean jumpHeld;
    private double lastX;
    private double runupSpeed;
    private double lastZ;
    private boolean hasLast;

    public LongJump() {
        super("long-jump", "Long Jump", "Allows you to jump further than normal.", MeteorCategory.MOVEMENT);
        on(Events.MOVE, this::onMove);
        on(Events.MOVEMENT, this::onMovementInput);
        on(Events.PACKET_RECEIVE, this::onPacketReceive);
    }

    @Override
    protected void onEnable() {
        stage = 0;
        jumping = false;
        hasLast = false;
    }

    private void onMovementInput(MovementInput input) {
        forward = input.forward();
        backward = input.backward();
        left = input.left();
        right = input.right();
        jumpHeld = input.jump();
    }

    private void onPacketReceive(PacketEvent event) {
        if (disableOnRubberband.get() && event.typeName().equals("ClientboundPlayerPositionPacket")) {
            info("Rubberband detected! Disabling...");
            toggle();
        }
    }

    private void onMove(PlayerMove move) {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead()) {
            return;
        }
        if (jumpMode.get() == JumpMode.Vanilla) {
            vanillaBoost(move, self);
        } else {
            burstBoost(move, self);
        }
        lastX = self.x();
        lastZ = self.z();
        hasLast = true;
    }

    private boolean moving() {
        return forward || backward || left || right;
    }

    /** Meteor's movement direction from the keys: yaw adjusted by back and strafe. */
    private double[] moveDirection(SelfView self) {
        float yaw = self.yaw();
        if (backward && !forward) {
            yaw += 180;
        }
        if (left && !right) {
            yaw -= 90;
        } else if (right && !left) {
            yaw += 90;
        }
        double radians = Math.toRadians(yaw);
        return new double[] {-Math.sin(radians), Math.cos(radians)};
    }

    private void vanillaBoost(PlayerMove move, SelfView self) {
        if (!moving() || !jumpHeld || Math.abs(move.y() - SPRINT_JUMP_Y) > 1.0E-4) {
            return;
        }
        double[] dir = moveDirection(self);
        move.setX(dir[0] * vanillaBoostFactor.get());
        move.setZ(dir[1] * vanillaBoostFactor.get());
    }

    private void burstBoost(PlayerMove move, SelfView self) {
        boolean onGround = move.onGround();
        if (stage != 0 && !onGround && autoDisable.get()) {
            jumping = true;
        }
        if (jumping && self.y() - Math.floor(self.y()) < 0.01) {
            jumping = false;
            info("Disabling after jump.");
            toggle();
            return;
        }
        if (onlyOnGround.get() && !onGround && stage == 0) {
            return;
        }
        double lastDist = hasLast ? Math.hypot(self.x() - lastX, self.z() - lastZ) : 0;

        if (moving() && (!onJump.get() || jumpHeld) && !self.touchingWater() && !self.touchingLava()) {
            double moveSpeed;
            switch (stage) {
                case 0 -> {
                    moveSpeed = WALK_SPEED * burstInitialSpeed.get();
                    runupSpeed = moveSpeed; // the runup the jump tick multiplies
                }
                case 1 -> {
                    move.setY(0.42);
                    // Meteor boosts the accumulated runup, not the base walk speed.
                    moveSpeed = Math.max(runupSpeed, lastDist) * burstBoostFactor.get();
                }
                case 2 -> moveSpeed = WALK_SPEED;
                default -> moveSpeed = Math.max(WALK_SPEED, lastDist - lastDist / 159);
            }
            double[] dir = moveDirection(self);
            move.setX(dir[0] * moveSpeed);
            move.setZ(dir[1] * moveSpeed);
            stage++;
        }
    }
}
