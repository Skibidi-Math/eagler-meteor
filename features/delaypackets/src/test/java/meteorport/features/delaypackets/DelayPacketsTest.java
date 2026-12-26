package meteorport.features.delaypackets;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DelayPacketsTest {

    private final DelayPackets module = new DelayPackets();

    @Test
    void theBlinkAllModeHoldsEveryKindOnTheModList() {
        // The mod's default: selectiveMode false, every registered class a target.
        assertThat(module.holds("ServerboundContainerClickPacket")).isTrue();
        assertThat(module.holds("ServerboundContainerButtonClickPacket")).isTrue();
        assertThat(module.holds("ServerboundMovePlayerPacket$Pos")).isTrue();
        assertThat(module.holds("ServerboundMovePlayerPacket$StatusOnly")).isTrue();
        assertThat(module.holds("ServerboundChatPacket")).isTrue();
        assertThat(module.holds("ServerboundKeepAlivePacket")).isTrue();
        assertThat(module.holds("ServerboundPunchPacket")).isTrue();
        assertThat(module.holds("ServerboundChatCommandSignedPacket")).isTrue();
    }

    @Test
    void onlyTheKindsOnTheListAreHeld() {
        // A packet the mod never registered is never held, blink-all or not.
        assertThat(module.holds("ClientboundSetTimePacket")).isFalse();
        assertThat(module.holds("ServerboundChatAckPacket")).isFalse();
        assertThat(module.holds("ServerboundPongPacket")).isFalse();
    }

    @Test
    void selectiveModeHoldsOnlyThePauseMarkedKinds() {
        // The mod's syncTargets in selective mode: only settings set false (PAUSE) are targets.
        module.selective.set(true);
        // Still ALLOW: not held.
        assertThat(module.holds("ServerboundContainerClickPacket")).isFalse();
        // Mark ClickSlot PAUSE: now it is held, and the ALLOW kinds still are not.
        setKind("ClickSlot", false);
        assertThat(module.holds("ServerboundContainerClickPacket")).isTrue();
        assertThat(module.holds("ServerboundChatPacket")).isFalse();
        setKind("ClickSlot", true);
        assertThat(module.holds("ServerboundContainerClickPacket")).isFalse();
    }

    @Test
    void aFreshHoldKeepsNothing() {
        assertThat(module.held()).isZero();
    }

    private void setKind(String name, boolean value) {
        // The kind settings are named exactly as the mod's screen shows them.
        for (incari.framework.setting.Setting<?> setting : module.settings()) {
            if (setting.name().equals(name) && setting instanceof incari.framework.setting.BooleanSetting bool) {
                bool.set(value);
                return;
            }
        }
        throw new AssertionError("No kind setting named " + name);
    }
}
