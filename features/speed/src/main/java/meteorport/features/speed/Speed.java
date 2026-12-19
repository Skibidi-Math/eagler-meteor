package meteorport.features.speed;

import incari.framework.event.Events;
import incari.framework.event.MovementInput;
import incari.framework.event.PacketEvent;
import incari.framework.event.PlayerMove;
import incari.framework.game.EffectView;
import incari.framework.game.PlayerView;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.util.Utils;

/**
 * Speed: modifies your movement speed when moving on the ground, Meteor's Speed.
 *
 * <p>Vanilla mode sets the step's horizontal velocity toward the held movement keys at the
 * configured blocks per second (Meteor's per-key computation), boosted by the Speed effect.
 * Strafe mode runs Meteor's staged jump-and-gain cycle: it hops on the first step, multiplies the
 * speed by the strafe multiplier on the jump, decays it over the airtime and resets on landing,
 * with the speed-limit cap for strict anticheats. The stage resets when a position packet (a
 * rubberband) arrives.
 *
 * <p>Known gaps against Meteor 1:1: the Speed/Slowness/Jump Boost reads go by the effect's display
 * name until the effect-id hook (docs/meteor/PATCHES.md, P-43); riding a vehicle can't be detected
 * (P-15), so the module keeps steering while mounted; Strafe's collision reset approximates
 * Meteor's box probe with the on-ground flag; and the {@code timer} override needs the tick-rate
 * hook (P-13) and is kept for Meteor-compatible profiles until then.
 */
public final class Speed extends MeteorModule {

    private enum Mode {
        /** A plain speed toward the held keys, Meteor's Vanilla. */
        Vanilla,
        /** The staged jump-and-gain cycle, Meteor's Strafe. */
        Strafe
    }

    /** The effects' display names, the facade's only handle on them (the id read is P-43). */
    private static final String SPEED_EFFECT = "Speed";

    private static final String SLOWNESS_EFFECT = "Slowness";
    private static final String JUMP_BOOST_EFFECT = "Jump Boost";

    private static final double DEFAULT_SPEED = 0.2873;
    private static final double DIAGONAL = 1 / Math.sqrt(2);

    private final ChoiceSetting<Mode> mode = settings()
            .choice("mode", "Mode", Mode.values(), Mode.Vanilla, value -> switch (value) {
                case Vanilla -> "Vanilla";
                case Strafe -> "Strafe";
            });
    private final FloatSetting vanillaSpeed = settings()
            .decimal("vanilla-speed", "Vanilla speed", 0, 20, 0.1f, 5.6f)
            .describedAs("The speed in blocks per second.")
            .visibleWhen(() -> mode.get() == Mode.Vanilla);
    private final FloatSetting strafeSpeed = settings()
            .decimal("strafe-speed", "Strafe speed", 0, 3, 0.1f, 1.6f)
            .describedAs("What the speed is multiplied by on each jump.")
            .visibleWhen(() -> mode.get() == Mode.Strafe);
    private final BooleanSetting speedLimit = settings()
            .bool("speed-limit", "Speed limit", false)
            .describedAs("Limits your speed on servers with very strict anticheats.")
            .visibleWhen(() -> mode.get() == Mode.Strafe);

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final FloatSetting timer =
            settings().decimal("timer", "Timer", 0.01f, 10, 0.01f, 1).describedAs("Timer override (needs P-13).");

    private final BooleanSetting inLiquids =
            settings().bool("in-liquids", "In liquids", false).describedAs("Uses speed when in lava or water.");
    private final BooleanSetting whenSneaking =
            settings().bool("when-sneaking", "When sneaking", false).describedAs("Uses speed when sneaking.");
    private final BooleanSetting onlyOnGround = settings()
            .bool("only-on-ground", "Only on ground", false)
            .describedAs("Uses speed only when standing on a block.")
            .visibleWhen(() -> mode.get() == Mode.Vanilla);

    /** The movement keys as this tick's MOVEMENT event read them. */
    private boolean forward;

    private boolean backward;
    private boolean left;
    private boolean right;

    /** Strafe's stage machine: 0 reset, 1 jump, 2 slowdown, 3 decay. */
    private int stage;

    private double distance;
    private double speed;
    private double lastX;
    private double lastZ;
    private boolean hasLastPosition;
    private final Utils.Timer limitWindow = new Utils.Timer();

    public Speed() {
        super("speed", "Speed", "Modifies your movement speed when moving on the ground.", MeteorCategory.MOVEMENT);
        tickEveryTick();
        on(Events.MOVEMENT, this::onMovement);
        on(Events.MOVE, this::onMove);
        on(Events.PACKET_RECEIVE, this::onPacketReceive);
    }

    @Override
    protected void onEnable() {
        reset();
        hasLastPosition = false;
    }

    @Override
    protected void onDisable() {
        reset();
    }

    private void reset() {
        stage = 0;
        distance = 0;
        speed = DEFAULT_SPEED;
    }

    private void onMovement(MovementInput input) {
        forward = input.forward();
        backward = input.backward();
        left = input.left();
        right = input.right();
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead()) {
            return;
        }
        if (mode.get() == Mode.Strafe) {
            // Meteor measures the distance walked in the last tick from xo/zo.
            if (hasLastPosition) {
                double dx = self.x() - lastX;
                double dz = self.z() - lastZ;
                distance = Math.sqrt(dx * dx + dz * dz);
            }
            lastX = self.x();
            lastZ = self.z();
            hasLastPosition = true;
        }
    }

    private void onMove(PlayerMove move) {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || stopSpeed(self, move)) {
            return;
        }

        if (mode.get() == Mode.Strafe) {
            strafe(game, self, move);
        } else {
            vanilla(game, self, move);
        }
    }

    private void onPacketReceive(PacketEvent packet) {
        if (packet.typeName().equals("ClientboundPlayerPositionPacket")) {
            // Meteor's onRubberband: the server moved us, so the staged speed restarts.
            reset();
        }
    }

    /** Whether the module should leave this step alone, Meteor's stopSpeed. */
    private boolean stopSpeed(SelfView self, PlayerMove move) {
        if (gliding(self) || self.climbing()) {
            return true;
        }
        if (!whenSneaking.get() && self.sneaking()) {
            return true;
        }
        if (onlyOnGround.get() && mode.get() == Mode.Vanilla && !move.onGround()) {
            return true;
        }
        return !inLiquids.get() && (self.touchingWater() || self.touchingLava());
    }

    /** Elytra flight inferred: an elytra on the chest while airborne (the gliding flag is P-17). */
    private static boolean gliding(SelfView self) {
        return "minecraft:elytra".equals(self.slot(37).itemId()) && !self.onGround();
    }

    /** Vanilla mode: the step's horizontal velocity becomes the configured pace toward the keys. */
    private void vanilla(MeteorGame game, SelfView self, PlayerMove move) {
        double perTick = vanillaSpeed.get() / 20.0;
        float yaw = self.yaw();
        double forwardX = -Math.sin(Math.toRadians(yaw));
        double forwardZ = Math.cos(Math.toRadians(yaw));
        double rightX = -forwardZ;
        double rightZ = forwardX;

        double velX = 0;
        double velZ = 0;
        boolean along = false;
        if (forward) {
            velX += forwardX * perTick;
            velZ += forwardZ * perTick;
            along = true;
        }
        if (backward) {
            velX -= forwardX * perTick;
            velZ -= forwardZ * perTick;
            along = true;
        }
        boolean across = false;
        if (right) {
            velX += rightX * perTick;
            velZ += rightZ * perTick;
            across = true;
        }
        if (left) {
            velX -= rightX * perTick;
            velZ -= rightZ * perTick;
            across = true;
        }
        if (along && across) {
            velX *= DIAGONAL;
            velZ *= DIAGONAL;
        }

        int amplifier = effectAmplifier(game, SPEED_EFFECT);
        if (amplifier >= 0) {
            double boost = (amplifier + 1) * 0.205;
            velX += velX * boost;
            velZ += velZ * boost;
        }

        move.setX(velX);
        move.setZ(velZ);
    }

    /** Strafe mode: Meteor's staged cycle, with the landing check standing in for its probe. */
    private void strafe(MeteorGame game, SelfView self, PlayerMove move) {
        boolean moving = forward || backward || left || right;
        switch (stage) {
            case 0 -> {
                if (moving) {
                    stage = 1;
                    speed = 1.18 * defaultSpeed(game) - 0.01;
                }
            }
            case 1 -> {
                if (moving && move.onGround()) {
                    move.setY(hop(game));
                    speed *= strafeSpeed.get();
                    stage = 2;
                }
            }
            case 2 -> {
                speed = distance - 0.76 * (distance - defaultSpeed(game));
                stage = 3;
            }
            case 3 -> {
                // Meteor resets on a predicted collision below or a vertical one; the port sees
                // only the ground flag, so the cycle restarts on landing.
                if (move.onGround() && move.y() <= 0) {
                    stage = 0;
                }
                speed = distance - (distance / 159.0);
            }
            default -> stage = 0;
        }

        speed = Math.max(speed, defaultSpeed(game));

        if (speedLimit.get()) {
            if (limitWindow.elapsed() > 2500L) {
                limitWindow.reset();
            }
            speed = Math.min(speed, limitWindow.elapsed() > 1250L ? 0.44 : 0.43);
        }

        // Meteor's transformStrafe: the pace goes along the keys' direction from the yaw.
        int forwardDir = forward ? 1 : backward ? -1 : 0;
        int sideDir = left ? 1 : right ? -1 : 0;
        if (forwardDir == 0 && sideDir == 0) {
            move.setX(0);
            move.setZ(0);
            return;
        }
        double strafe = 90 * sideDir;
        if (forwardDir != 0) {
            strafe *= forwardDir * 0.5f;
        }
        float adjusted = self.yaw() - (float) strafe;
        if (forwardDir < 0) {
            adjusted -= 180;
        }
        double yawRadians = Math.toRadians(adjusted);
        move.setX(-Math.sin(yawRadians) * speed);
        move.setZ(Math.cos(yawRadians) * speed);
    }

    /** The plain walk pace with the Speed and Slowness effects folded in, Meteor's defaultSpeed. */
    private double defaultSpeed(MeteorGame game) {
        double pace = DEFAULT_SPEED;
        int speedAmplifier = effectAmplifier(game, SPEED_EFFECT);
        if (speedAmplifier >= 0) {
            pace *= 1.0 + 0.2 * (speedAmplifier + 1);
        }
        int slownessAmplifier = effectAmplifier(game, SLOWNESS_EFFECT);
        if (slownessAmplifier >= 0) {
            pace /= 1.0 + 0.2 * (slownessAmplifier + 1);
        }
        return pace;
    }

    /** The jump height with Jump Boost folded in, Meteor's getHop. */
    private double hop(MeteorGame game) {
        double height = 0.40123128;
        int amplifier = effectAmplifier(game, JUMP_BOOST_EFFECT);
        if (amplifier >= 0) {
            height += (amplifier + 1) * 0.1;
        }
        return height;
    }

    /**
     * The amplifier of the effect the player shows under {@code name} (its display name, not the
     * id: the id read is docs/meteor/PATCHES.md P-43), or -1 when they have none.
     */
    private static int effectAmplifier(MeteorGame game, String name) {
        PlayerView player = game.player();
        if (player == null) {
            return -1;
        }
        for (int i = 0; i < player.effectCount(); i++) {
            EffectView effect = player.effect(i);
            if (effect.name().equalsIgnoreCase(name)) {
                return effect.amplifier();
            }
        }
        return -1;
    }
}
