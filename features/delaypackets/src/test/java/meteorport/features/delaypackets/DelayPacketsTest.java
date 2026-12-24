package meteorport.features.delaypackets;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DelayPacketsTest {

    private final DelayPackets module = new DelayPackets();

    @Test
    void theContainerPacketsAreWhatTheHoldKeeps() {
        assertThat(module.holds("ServerboundContainerClickPacket")).isTrue();
        assertThat(module.holds("ServerboundContainerClickPacket$1")).isTrue();
        assertThat(module.holds("ServerboundContainerButtonClickPacket")).isTrue();
        assertThat(module.holds("ServerboundMovePlayerPacket$Pos")).isFalse();
        assertThat(module.holds("ServerboundChatPacket")).isFalse();
    }

    @Test
    void eitherKindCanBeToldApart() {
        assertThat(module.containerClicks.get()).isTrue();
        assertThat(module.containerButtons.get()).isTrue();
    }

    @Test
    void allPacketsCoversTheModsList() {
        module.allPackets.set(true);
        assertThat(module.holds("ServerboundMovePlayerPacket$Pos")).isTrue();
        assertThat(module.holds("ServerboundChatPacket")).isTrue();
        assertThat(module.holds("ServerboundPongPacket")).isFalse();
    }

    @Test
    void aFreshHoldKeepsNothing() {
        assertThat(module.held()).isZero();
    }
}
