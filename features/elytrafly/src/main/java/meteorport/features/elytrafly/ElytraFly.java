package meteorport.features.elytrafly;

import incari.framework.event.Events;
import incari.framework.event.PacketEvent;
import incari.framework.event.PlayerMove;
import incari.framework.game.GameKey;
import incari.framework.lang.Lang;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.FloatSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.InvUtils;
import meteorport.util.Utils;

/**
 * ElytraFly: gives you more control over your elytra, Meteor's ElytraFly.
 *
 * <p>Vanilla mode rewrites the flight's step through the port's move event: the fall multiplier
 * tames the descent, the horizontal and vertical speeds follow the movement keys with the
 * acceleration ramp, and stop-in-water, no-unloaded-chunks, the no-crash look-ahead and auto-hover
 * watch the world around you. Pitch40 mode pitches you between its bounds at the configured
 * rotation speeds so the elytra's own physics ride the descent and the climb. The inventory group
 * replaces a broken elytra, replenishes fireworks and swaps the chest slot, and autopilot steers
 * forward above the minimum height, spending rockets on its delay.
 *
 * <p>Known gaps against Meteor 1:1: Meteor's Packet and Bounce modes are not ported (Packet needs
 * move-packet construction, docs/meteor/PATCHES.md P-09; Bounce needs key setters and the
 * elytra-start command packet, P-14 and P-09), auto-take-off jumps but can't send the start-flying
 * packet, gliding is inferred from an elytra on the chest while airborne (P-17), and insta-drop
 * needs the on-ground status packet (P-09) - its setting is kept for Meteor-compatible profiles.
 */
public final class ElytraFly extends MeteorModule {

    private enum Mode {
        /** The key-driven flight, Meteor's Vanilla. */
        Vanilla,
        /** The 40-degree pitch cycle, Meteor's Pitch40. */
        Pitch40
    }

    private enum ChestSwapMode {
        /** Swap the chest slot when the module turns on and off. */
        Always,
        /** Leave the chest slot alone. */
        Never,
        /** Swap the elytra off when you next land. */
        WaitForGround
    }

    private static final String ELYTRA = "minecraft:elytra";
    private static final String FIREWORK_ROCKET = "minecraft:firework_rocket";
    private static final int CHEST_SLOT = 38;

    private final ChoiceSetting<Mode> mode = settings()
            .choice("mode", "Mode", Mode.values(), Mode.Vanilla, value -> switch (value) {
                case Vanilla -> "Vanilla";
                case Pitch40 -> "Pitch 40";
            });
    private final BooleanSetting autoTakeOff = settings()
            .bool("auto-take-off", "Auto take off", false)
            .describedAs("Jumps for you when you hold the jump key (the deploy packet is a gap).")
            .visibleWhen(() -> mode.get() == Mode.Vanilla);
    private final FloatSetting fallMultiplier = settings()
            .decimal("fall-multiplier", "Fall multiplier", 0, 1, 0.01f, 0.01f)
            .describedAs("Controls how fast will you go down naturally.")
            .visibleWhen(() -> mode.get() == Mode.Vanilla);
    private final FloatSetting horizontalSpeed = settings()
            .decimal("horizontal-speed", "Horizontal speed", 0, 5, 0.1f, 1)
            .describedAs("How fast you go forward and backward, in blocks per tick.")
            .visibleWhen(() -> mode.get() == Mode.Vanilla);
    private final FloatSetting verticalSpeed = settings()
            .decimal("vertical-speed", "Vertical speed", 0, 5, 0.1f, 1)
            .describedAs("How fast you go up and down.")
            .visibleWhen(() -> mode.get() == Mode.Vanilla);
    private final BooleanSetting acceleration = settings()
            .bool("acceleration", "Acceleration", false)
            .describedAs("Ramps the horizontal speed up while you move.")
            .visibleWhen(() -> mode.get() == Mode.Vanilla);
    private final FloatSetting accelerationStep = settings()
            .decimal("acceleration-step", "Acceleration step", 0.1f, 5, 0.1f, 1)
            .visibleWhen(() -> mode.get() == Mode.Vanilla && acceleration.get());
    private final FloatSetting accelerationMin = settings()
            .decimal("acceleration-start", "Acceleration start", 0, 5, 0.1f, 0)
            .visibleWhen(() -> mode.get() == Mode.Vanilla && acceleration.get());
    private final BooleanSetting stopInWater = settings()
            .bool("stop-in-water", "Stop in water", true)
            .describedAs("Stops flying in water.")
            .visibleWhen(() -> mode.get() == Mode.Vanilla);
    private final BooleanSetting noUnloadedChunks = settings()
            .bool("no-unloaded-chunks", "No unloaded chunks", true)
            .describedAs("Stops you from going into unloaded chunks.");
    private final BooleanSetting autoHover = settings()
            .bool("auto-hover", "Auto hover", false)
            .describedAs("Automatically hovers just off the ground while you sneak.")
            .visibleWhen(() -> mode.get() == Mode.Vanilla);
    private final BooleanSetting noCrash = settings()
            .bool("no-crash", "No crash", false)
            .describedAs("Stops you from going into walls.")
            .visibleWhen(() -> mode.get() == Mode.Vanilla);
    private final IntSetting crashLookAhead = settings()
            .integer("crash-look-ahead", "Crash look ahead", 1, 15, 5)
            .describedAs("Distance to look ahead when flying.")
            .visibleWhen(() -> mode.get() == Mode.Vanilla && noCrash.get());

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting instaDrop = settings()
            .bool("insta-drop", "Insta drop", false)
            .describedAs("Makes you drop out of flight instantly (needs P-09).")
            .visibleWhen(() -> mode.get() == Mode.Vanilla);

    private final FloatSetting pitch40Lower = settings()
            .decimal("pitch40-lower-bounds", "Pitch40 lower bounds", -128, 360, 1, 180)
            .describedAs("Below this height the module pitches you upwards.")
            .visibleWhen(() -> mode.get() == Mode.Pitch40);
    private final FloatSetting pitch40Upper = settings()
            .decimal("pitch40-upper-bounds", "Pitch40 upper bounds", -128, 360, 1, 220)
            .describedAs("Above this height the module pitches you downwards.")
            .visibleWhen(() -> mode.get() == Mode.Pitch40);
    private final FloatSetting pitch40Up = settings()
            .decimal("pitch40-rotate-speed-up", "Pitch40 rotate speed up", 1, 20, 0.05f, 5.45f)
            .describedAs("The pitch rotation upwards, in degrees per tick.")
            .visibleWhen(() -> mode.get() == Mode.Pitch40);
    private final FloatSetting pitch40Down = settings()
            .decimal("pitch40-rotate-speed-down", "Pitch40 rotate speed down", 0.5f, 2, 0.01f, 0.9f)
            .describedAs("The pitch rotation downwards, in degrees per tick.")
            .visibleWhen(() -> mode.get() == Mode.Pitch40);

    private final BooleanSetting replace = settings()
            .bool("elytra-replace", "Elytra replace", false)
            .describedAs("Replaces a broken elytra with a new elytra.");
    private final IntSetting replaceDurability = settings()
            .integer("replace-durability", "Replace durability", 1, 500, 2)
            .describedAs("The durability threshold your elytra will be replaced at.")
            .visibleWhen(replace::get);
    private final ChoiceSetting<ChestSwapMode> chestSwap = settings()
            .choice("chest-swap", "Chest swap", ChestSwapMode.values(), ChestSwapMode.Never, value -> switch (value) {
                case Always -> "Always";
                case Never -> "Never";
                case WaitForGround -> "Wait for ground";
            });
    private final BooleanSetting replenish = settings()
            .bool("replenish-fireworks", "Replenish fireworks", false)
            .describedAs("Moves fireworks into a selected hotbar slot.");
    private final IntSetting replenishSlot = settings()
            .integer("replenish-slot", "Replenish slot", 1, 9, 9)
            .describedAs("The slot the fireworks are moved to.")
            .visibleWhen(replenish::get);

    private final BooleanSetting autoPilot = settings()
            .bool("auto-pilot", "Auto pilot", false)
            .describedAs("Moves forward while elytra flying.")
            .visibleWhen(() -> mode.get() == Mode.Vanilla);
    private final BooleanSetting useFireworks = settings()
            .bool("use-fireworks", "Use fireworks", false)
            .describedAs("Uses firework rockets every so many seconds.")
            .visibleWhen(() -> autoPilot.get() && mode.get() == Mode.Vanilla);
    private final FloatSetting fireworkDelay = settings()
            .decimal("firework-delay", "Firework delay", 1, 20, 0.5f, 8)
            .describedAs("The delay in seconds between the rockets.")
            .visibleWhen(() -> useFireworks.get() && mode.get() == Mode.Vanilla);
    private final FloatSetting minimumHeight = settings()
            .decimal("minimum-height", "Minimum height", -128, 320, 1, 120)
            .describedAs("Autopilot only steers above this height.")
            .visibleWhen(() -> autoPilot.get() && mode.get() == Mode.Vanilla);

    /** The acceleration ramp's value, Meteor's mode field. */
    private double ramp;
    /** Ticks left until autopilot's next rocket. */
    private double fireworkTicksLeft;
    /** The autopilot's forward steer, released once you're out of flight. */
    private boolean steeringForward;
    /** Whether the jump key was held, so a fresh hold is counted once (auto-take-off). */
    private boolean lastJumpDown;

    private boolean countingJumps;
    private int jumpTimer;
    /** The pitch Pitch40 holds, and whether it is descending. */
    private float pitch40Pitch;

    private boolean pitchingDown = true;
    /** Whether the chest slot still has to be swapped back on landing. */
    private boolean swapChestOnGround;

    public ElytraFly() {
        super("elytrafly", "Elytra Fly", "Gives you more control over your elytra.", MeteorCategory.MOVEMENT);
        tickEveryTick();
        on(Events.MOVE, this::onMove);
        on(Events.PACKET_RECEIVE, this::onPacketReceive);
    }

    @Override
    protected void onEnable() {
        ramp = 0;
        fireworkTicksLeft = 0;
        steeringForward = false;
        lastJumpDown = false;
        countingJumps = false;
        jumpTimer = 0;
        pitchingDown = true;
        pitch40Pitch = 37.72f;
        swapChestOnGround = false;

        MeteorGame game = meteor();
        if (game == null || game.self() == null) {
            return;
        }
        SelfView self = game.self();
        if (chestSwap.get() == ChestSwapMode.Always
                && !ELYTRA.equals(self.slot(CHEST_SLOT).itemId())) {
            swapElytraIn(self);
        }
        if (mode.get() == Mode.Pitch40) {
            // Meteor's check: the module is pointless below the bounds, so it turns itself off.
            if (self.y() < pitch40Upper.get()) {
                error(Lang.tr("Player must be above upper bounds!"));
                setEnabled(false);
            } else if (self.y() - 40 < pitch40Lower.get()) {
                error(Lang.tr("Player must be at least 40 blocks above the lower bounds!"));
                setEnabled(false);
            }
        }
    }

    @Override
    protected void onDisable() {
        MeteorGame game = meteor();
        if (game == null || game.self() == null) {
            return;
        }
        SelfView self = game.self();
        if (chestSwap.get() == ChestSwapMode.Always
                && ELYTRA.equals(self.slot(CHEST_SLOT).itemId())) {
            swapElytraOut(self);
        } else if (chestSwap.get() == ChestSwapMode.WaitForGround) {
            swapChestOnGround = true;
        }
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead() || !ELYTRA.equals(self.slot(CHEST_SLOT).itemId())) {
            return;
        }

        if (replenish.get()) {
            replenishFireworks(self);
        }
        if (replace.get()) {
            replaceBrokenElytra(self);
        }
        if (swapChestOnGround && self.onGround()) {
            swapChestOnGround = false;
            swapElytraOut(self);
        }

        if (mode.get() == Mode.Pitch40) {
            pitch40(self);
        } else {
            autoTakeOff(game, self);
            autopilot(self);
        }
    }

    private void onMove(PlayerMove move) {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null
                || world == null
                || !ELYTRA.equals(self.slot(CHEST_SLOT).itemId())) {
            return;
        }
        if (mode.get() == Mode.Pitch40) {
            // Pitch40 flies on the elytra's own physics: the pitch does the work.
            return;
        }
        if (!flying(self)) {
            steeringForward = false;
            return;
        }

        if (self.touchingWater() && stopInWater.get()) {
            // Meteor re-sends the start-flying command here; the port can't, so the step is
            // left to the game and the server pops you out of flight.
            return;
        }

        double velY = move.y();
        if (velY < 0) {
            velY *= fallMultiplier.get();
        } else if (velY > 0) {
            velY = 0;
        }

        boolean forwardDown = game.isDown(GameKey.FORWARD) || steeringForward;
        boolean backDown = game.isDown(GameKey.BACK);
        boolean leftDown = game.isDown(GameKey.LEFT);
        boolean rightDown = game.isDown(GameKey.RIGHT);
        rampAcceleration(forwardDown || backDown || leftDown || rightDown);

        double velX = 0;
        double velZ = 0;
        float yaw = self.yaw();
        double forwardX = -Math.sin(Math.toRadians(yaw)) * 0.1;
        double forwardZ = Math.cos(Math.toRadians(yaw)) * 0.1;
        double rightX = -forwardZ;
        double rightZ = forwardX;

        if (forwardDown) {
            velX += forwardX * getSpeed() * 10;
            velZ += forwardZ * getSpeed() * 10;
        } else if (backDown) {
            velX -= forwardX * getSpeed() * 10;
            velZ -= forwardZ * getSpeed() * 10;
        }
        if (rightDown) {
            velX += rightX * getSpeed() * 10;
            velZ += rightZ * getSpeed() * 10;
        } else if (leftDown) {
            velX -= rightX * getSpeed() * 10;
            velZ -= rightZ * getSpeed() * 10;
        }
        if ((forwardDown || backDown) && (rightDown || leftDown)) {
            double diagonal = 1 / Math.sqrt(2);
            velX *= diagonal;
            velZ *= diagonal;
        }

        if (game.isDown(GameKey.JUMP)) {
            velY += 0.5 * verticalSpeed.get();
        } else if (game.isDown(GameKey.SNEAK)) {
            velY -= 0.5 * verticalSpeed.get();
        }

        if (noUnloadedChunks.get()) {
            if (!world.isLoaded((int) Math.floor(self.x() + velX), (int) Math.floor(self.z() + velZ))) {
                velX = 0;
                velZ = 0;
            }
        }

        move.set(velX, velY, velZ);

        if (noCrash.get()) {
            double horizontal = Math.sqrt(velX * velX + velZ * velZ);
            if (horizontal > 0.001) {
                meteorport.game.HitView hit =
                        world.raycast(self.x(), self.eyeY(), self.z(), velX, 0, velZ, crashLookAhead.get());
                if ("block".equals(hit.kind())) {
                    move.setX(0);
                    move.setZ(0);
                }
            }
        }

        if (autoHover.get() && game.isDown(GameKey.SNEAK)) {
            hover(world, self, move);
        }
    }

    private void onPacketReceive(PacketEvent packet) {
        if (packet.typeName().equals("ClientboundPlayerPositionPacket")) {
            ramp = 0;
        }
    }

    /** Whether the player is treated as in flight: elytra on, off the ground (the flag is P-17). */
    private static boolean flying(SelfView self) {
        return !self.onGround();
    }

    /** The acceleration ramp, Meteor's handleAcceleration. */
    private void rampAcceleration(boolean moving) {
        if (!acceleration.get()) {
            ramp = 0;
            return;
        }
        if (!moving) {
            ramp = 0;
            return;
        }
        ramp = Math.min(ramp + accelerationMin.get() + accelerationStep.get() * 0.1, horizontalSpeed.get());
    }

    private double getSpeed() {
        return acceleration.get() ? ramp : horizontalSpeed.get();
    }

    /** Auto take-off: holding the jump key jumps; the deploy packet itself is a gap. */
    private void autoTakeOff(MeteorGame game, SelfView self) {
        if (!autoTakeOff.get()) {
            return;
        }
        boolean jumpDown = game.isDown(GameKey.JUMP);
        if (jumpDown && !lastJumpDown && !flying(self)) {
            jumpTimer = 0;
            countingJumps = true;
        }
        if (countingJumps) {
            jumpTimer++;
        }
        if (jumpDown && countingJumps && jumpTimer >= 8) {
            jumpTimer = 0;
            countingJumps = false;
            self.jump();
        }
        lastJumpDown = jumpDown;
    }

    /** Autopilot: steer forward above the minimum height and spend rockets on the delay. */
    private void autopilot(SelfView self) {
        if (autoPilot.get() && flying(self) && self.y() > minimumHeight.get()) {
            steeringForward = true;
        }
        if (!useFireworks.get() || !flying(self)) {
            return;
        }
        if (fireworkTicksLeft <= 0) {
            fireworkTicksLeft = fireworkDelay.get() * 20;
            int rocket = InvUtils.findHotbar(self, FIREWORK_ROCKET);
            if (rocket >= 0) {
                int saved = self.selectedSlot();
                InvUtils.select(self, rocket);
                self.useItem();
                self.swingHand(false);
                if (saved != rocket) {
                    InvUtils.select(self, saved);
                }
            }
        }
        fireworkTicksLeft--;
    }

    /** Pitch40: pitch down to the lower bounds, climb at -54.77, ease back to the dive. */
    private void pitch40(SelfView self) {
        if (pitchingDown && self.y() <= pitch40Lower.get()) {
            pitchingDown = false;
        } else if (!pitchingDown && self.y() >= pitch40Upper.get()) {
            pitchingDown = true;
        }

        if (!pitchingDown) {
            pitch40Pitch -= randPitch(pitch40Up.get(), 1.0f);
            if (pitch40Pitch < -54.77f) {
                pitch40Pitch = -54.77f;
                pitchingDown = true;
            }
        } else if (pitch40Pitch < 37.72f) {
            pitch40Pitch += randPitch(pitch40Down.get(), 0.5f);
        }

        self.setRotation(self.yaw(), pitch40Pitch);
    }

    /** A pitch step with a little variance, Meteor's randPitch. */
    private static float randPitch(float pitch, float bound) {
        return (float) (pitch + (bound * (Utils.RANDOM.nextDouble() - 0.5)));
    }

    /** Auto hover: sink slowly onto the ground under you and clamp the view's pitch. */
    private void hover(WorldView world, SelfView self, PlayerMove move) {
        int belowX = (int) Math.floor(self.x());
        int belowZ = (int) Math.floor(self.z());
        int feetY = (int) Math.floor(self.y());
        boolean underCollidable = collidable(world, belowX, feetY - 1, belowZ);
        boolean under2Collidable = collidable(world, belowX, feetY - 2, belowZ);

        float clamped = Math.max(-50f, Math.min(20f, self.pitch()));
        if (!underCollidable && under2Collidable) {
            move.setY(-0.1f);
            self.setRotation(self.yaw(), clamped);
        } else if (underCollidable) {
            move.setY(-0.03f);
            self.setRotation(self.yaw(), clamped);
            if (self.y() <= feetY - 1 + 1.34f) {
                move.setY(0);
            }
        }
    }

    /** Whether the block holds you up: solid, or liquid as Meteor's fluid check is. */
    private static boolean collidable(WorldView world, int x, int y, int z) {
        var block = world.block(x, y, z);
        return block.isSolid() || block.isLiquid();
    }

    /** Moves the first firework stack in the main inventory into the chosen hotbar slot. */
    private void replenishFireworks(SelfView self) {
        int slot = InvUtils.findInventory(self, FIREWORK_ROCKET);
        if (slot >= 0) {
            InvUtils.move(self, slot, replenishSlot.get() - 1);
        }
    }

    /** Swaps a fresh elytra in when the worn one is at the durability threshold. */
    private void replaceBrokenElytra(SelfView self) {
        if (!ELYTRA.equals(self.slot(CHEST_SLOT).itemId())) {
            return;
        }
        if (self.slot(CHEST_SLOT).durabilityLeft() > replaceDurability.get()) {
            return;
        }
        for (int i = 0; i < CHEST_SLOT; i++) {
            var stack = self.slot(i);
            if (stack.itemId().equals(ELYTRA) && stack.durabilityLeft() > replaceDurability.get()) {
                InvUtils.move(self, i, CHEST_SLOT);
                return;
            }
        }
    }

    /** Puts an elytra from the inventory on the chest slot. */
    private void swapElytraIn(SelfView self) {
        for (int i = 0; i < CHEST_SLOT; i++) {
            if (self.slot(i).itemId().equals(ELYTRA)) {
                InvUtils.move(self, i, CHEST_SLOT);
                return;
            }
        }
    }

    /** Swaps whatever the chest slot holds back into the inventory, Meteor's chest swap back. */
    private void swapElytraOut(SelfView self) {
        var chest = self.slot(CHEST_SLOT);
        if (chest.empty()) {
            return;
        }
        for (int i = 9; i < CHEST_SLOT; i++) {
            if (self.slot(i).empty()) {
                InvUtils.move(self, CHEST_SLOT, i);
                return;
            }
        }
    }
}
