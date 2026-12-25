package incari.client.modules;

import static org.assertj.core.api.Assertions.assertThat;

import net.minecraft.network.protocol.game.ServerboundChatPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import org.junit.jupiter.api.Test;

class PacketNamesTest {

    @Test
    void modulesGetNamesWithoutThePackage() {
        assertThat(PacketNames.of(ServerboundChatPacket.class)).isEqualTo("ServerboundChatPacket");
        assertThat(PacketNames.of(ServerboundMovePlayerPacket.Pos.class)).isEqualTo("ServerboundMovePlayerPacket$Pos");
    }
}
