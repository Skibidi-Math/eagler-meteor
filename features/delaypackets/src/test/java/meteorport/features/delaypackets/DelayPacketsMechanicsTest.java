package meteorport.features.delaypackets;

import static org.assertj.core.api.Assertions.assertThat;

import incari.framework.event.PacketEvent;
import incari.framework.setting.Key;
import incari.framework.testing.TestGame;
import org.junit.jupiter.api.Test;

/**
 * The blink's mechanics, end to end through the framework's event channels: the key starts it,
 * targeted packets are held (cancelled for now), the cap degrades to passing through, the world
 * leaving ends it quietly, and the module's own toggle is the mod's button, opening the list.
 */
class DelayPacketsMechanicsTest {

    /** The mod's blink bind, the module's toggle key (its PacketPauseKeybind). */
    private static final Key BLINK = Key.keyboard(64);

    private final DelayPackets module = new DelayPackets();
    private final TestGame game = new TestGame(module);

    @Test
    void theKeyStartsTheBlinkAndHoldsTargetedPackets() {
        startBlink();
        assertThat(module.held()).isZero();

        // The mod's kinds are held: cancelled on the way out and counted.
        assertThat(send("ServerboundChatPacket")).isTrue();
        assertThat(send("ServerboundMovePlayerPacket$Pos")).isTrue();
        assertThat(module.held()).isEqualTo(2);

        // A kind the mod never registered passes through untouched.
        assertThat(send("ServerboundPongPacket")).isFalse();
        assertThat(module.held()).isEqualTo(2);
    }

    @Test
    void pastTheCapTheHoldPassesPacketsThrough() {
        startBlink();
        for (int i = 0; i < 4096; i++) {
            assertThat(send("ServerboundChatPacket")).isTrue();
        }
        assertThat(module.held()).isEqualTo(4096);
        // The next one is neither cancelled nor held: the hold degrades to passing packets
        // through, never dropping one on the floor - the release would replay a truncated
        // trail otherwise, and the server's idea of the player would never catch up.
        assertThat(send("ServerboundChatPacket")).isFalse();
        assertThat(module.held()).isEqualTo(4096);
    }

    @Test
    void leavingTheWorldEndsTheBlinkQuietly() {
        startBlink();
        assertThat(send("ServerboundChatPacket")).isTrue();
        assertThat(module.held()).isEqualTo(1);

        game.leave();
        // The mod's WorldEvent force-resume: the pause ends with the world, quietly, so the
        // next world doesn't open with packets silently held.
        assertThat(module.isEnabled()).isFalse();
        assertThat(module.held()).isZero();

        // And with the blink off, packets pass again.
        assertThat(send("ServerboundChatPacket")).isFalse();
    }

    @Test
    void theModulesOwnToggleIsTheButtonNotTheBlink() {
        // On by anything but the key or the on command (the menu's card, a profile): the mod's
        // button, which turns straight back off - the blink never starts.
        module.setEnabled(true);
        assertThat(module.isEnabled()).isFalse();
        assertThat(module.held()).isZero();
        assertThat(send("ServerboundChatPacket")).isFalse();
    }

    @Test
    void theShippedBlinkKeySurvivesTheProfileLoad() {
        // The system's load (TestGame's constructor already ran it) resets every setting a
        // profile doesn't carry to its default - the blink key must ship as that default, or
        // the load wipes it to none and F7 never fires (the first F7 bug, whose saved wipe the
        // format-3 migration also drops).
        assertThat(module.toggleKey().get()).isEqualTo(BLINK);
        assertThat(module.toggleKey().defaultValue()).isEqualTo(BLINK);
    }

    @Test
    void theBlinkKeyDoesNothingWithoutAWorld() {
        // The mod's keybind returns before it pauses anything with no world; the press must not
        // arm a phantom blink that starts holding the moment a server is joined.
        game.hold(BLINK, true);
        game.press(BLINK);
        game.tick();
        game.hold(BLINK, false);
        assertThat(module.isEnabled()).isFalse();
        assertThat(module.held()).isZero();
        // And joining afterwards starts nothing on its own.
        game.join();
        assertThat(module.isEnabled()).isFalse();
        assertThat(send("ServerboundChatPacket")).isFalse();
    }

    /** Presses the blink bind, as a player would: in a world, held, clicked, one tick, released. */
    private void startBlink() {
        game.join();
        game.hold(BLINK, true);
        game.press(BLINK);
        game.tick();
        game.hold(BLINK, false);
        assertThat(module.isEnabled()).as("the blink key turns the module on").isTrue();
    }

    /** Fires one outgoing packet through the event channel; true when a module cancelled it. */
    private boolean send(String typeName) {
        PacketEvent event = new PacketEvent();
        event.reset(typeName, new Object());
        return game.system().events().firePacketSend(event);
    }
}
