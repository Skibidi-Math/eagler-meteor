package meteorport.features.antiafk;

import incari.framework.event.Events;
import incari.framework.event.MovementInput;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.IntSetting;
import incari.framework.setting.StringSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.util.Rotations;
import meteorport.util.Utils;

/**
 * AntiAFK: performs different actions to prevent getting kicked while AFK.
 *
 * <p>Meteor's action set, on the port's surfaces: random jumps and hand swings, sneaking in short
 * bursts (the movement keys' sneak), a spin fed to the server through the rotation queue (or to
 * the client's view), random hotbar switches, and chat messages on a timer.
 *
 * <p>Known gaps against Meteor 1:1: strafing left and right holds the movement keys themselves,
 * which the port can't press yet (docs/meteor/PATCHES.md, P-17 input injection), so the strafe
 * setting stands by and a warning tells you when it's on. The message list is one string of
 * messages separated by {@code ;} until the settings screen renders text lists.
 */
public final class AntiAFK extends MeteorModule {

    /** Splits the message list; {@code ;} is no regex. */
    private static final java.util.regex.Pattern MESSAGE_SPLIT = java.util.regex.Pattern.compile(";");

    private enum SpinMode {
        /** The server sees the spin, through the movement packets' rotations. */
        Server,
        /** The player's view turns; the server follows the client's look. */
        Client
    }

    private final BooleanSetting jump = settings().bool("jump", "Jump", true);
    private final BooleanSetting swing = settings().bool("swing", "Swing", false);
    private final BooleanSetting sneak = settings().bool("sneak", "Sneak", false);
    private final IntSetting sneakTime = settings()
            .integer("sneak-time", "Sneak time (ticks)", 1, 40, 5)
            .describedAs("How many ticks to stay sneaked.");
    private final BooleanSetting strafe = settings()
            .bool("strafe", "Strafe", false)
            .describedAs("Needs input injection (P-17) before it can move the keys.");
    private final BooleanSetting spin = settings().bool("spin", "Spin", true);
    private final ChoiceSetting<SpinMode> spinMode = settings()
            .choice("spin-mode", "Spin mode", SpinMode.values(), SpinMode.Server, mode -> switch (mode) {
                case Server -> "Server";
                case Client -> "Client";
            });
    private final IntSetting spinSpeed =
            settings().integer("speed", "Spin speed", 1, 45, 7).describedAs("Degrees the spin turns per tick.");
    private final IntSetting pitch = settings()
            .integer("pitch", "Spin pitch", -90, 90, 0)
            .describedAs("The pitch the server sees while the spin runs.");
    private final BooleanSetting switchHotbar = settings().bool("switch-hotbar", "Switch hotbar", false);
    private final IntSetting switchDelay = settings().integer("switch-delay", "Switch delay (s)", 1, 30, 5);
    private final BooleanSetting randomHotbarSlot = settings().bool("random-slot", "Random slot", true);
    private final BooleanSetting sendMessages = settings().bool("send-messages", "Send messages", false);
    private final BooleanSetting randomMessage = settings().bool("random", "Random message", false);
    private final IntSetting delay = settings().integer("delay", "Message delay (s)", 0, 30, 15);
    private final StringSetting messages = settings()
            .add(new StringSetting("messages", "Messages", "Meteor on top!;Meteor on crack!"))
            .describedAs("Messages separated by ';' (text lists render in the settings screen later).");

    private int messageTimer;
    private int messageIndex;
    private int sneakTimer;
    private int hotbarTimer;
    private float spinYaw;

    public AntiAFK() {
        super("antiafk", "Anti AFK", "Performs actions to prevent getting kicked while AFK.", MeteorCategory.PLAYER);
        tickEveryTick();
        on(Events.MOVEMENT, this::onMovement);
    }

    @Override
    protected void onEnable() {
        MeteorGame game = meteor();
        spinYaw = game != null && game.self() != null ? game.self().yaw() : 0;
        messageTimer = delay.get() * 20;
        hotbarTimer = switchDelay.get() * 20;
        sneakTimer = 0;
        if (strafe.get() && meteor() != null) {
            warning("Strafe needs input injection (P-17) and does nothing yet.");
        }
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

        if (jump.get() && self.onGround() && Utils.RANDOM.nextInt(99) == 0) {
            self.jump();
        }

        if (swing.get() && Utils.RANDOM.nextInt(99) == 0) {
            self.swingHand(false);
        }

        if (spin.get()) {
            spinYaw += spinSpeed.get();
            if (spinMode.get() == SpinMode.Client) {
                self.setRotation(Rotations.wrapDegrees(spinYaw), self.pitch());
            } else {
                Rotations.queue(Rotations.wrapDegrees(spinYaw), pitch.get(), Rotations.PRIORITY_LOW, 1, false);
            }
        }

        if (switchHotbar.get() && --hotbarTimer <= 0) {
            int current = self.selectedSlot();
            int next = randomHotbarSlot.get() ? Utils.randomInt(0, 8) : (current + 1) % 9;
            if (next != current) {
                self.setSelectedSlot(next);
            }
            hotbarTimer = switchDelay.get() * 20;
        }

        if (sendMessages.get() && --messageTimer <= 0) {
            String text = messages.get();
            String[] list = text == null ? new String[0] : MESSAGE_SPLIT.split(text);
            if (list.length > 0 && !list[0].isBlank()) {
                int index;
                if (randomMessage.get()) {
                    index = Utils.randomInt(0, list.length - 1);
                } else {
                    messageIndex = (messageIndex + 1) % list.length;
                    index = messageIndex;
                }
                game.sendChat(list[index].trim());
            }
            messageTimer = Math.max(1, delay.get() * 20);
        }
    }

    private void onMovement(MovementInput input) {
        if (!sneak.get()) {
            return;
        }
        // Sneak in bursts: hold for sneakTime ticks, then wait roughly five seconds.
        if (sneakTimer++ >= sneakTime.get()) {
            input.setSneak(false);
            if (Utils.RANDOM.nextInt(99) == 0) {
                sneakTimer = 0;
            }
        } else {
            input.setSneak(true);
        }
        // Strafe would set the left/right keys here once P-17 (input injection) lands.
    }
}
