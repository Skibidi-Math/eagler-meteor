package incari.net.eagler;

import static org.assertj.core.api.Assertions.assertThat;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The Login Success the Eagler stage writes, in each version's layout. */
class VanillaLoginTest {

    private static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-000000000042");

    /** Reads Login Success up to its session id (26.2 and later); what's left is returned. */
    private static ByteBuf readUpToSession(int protocol) {
        ByteBuf packet = VanillaLogin.loginSuccess(UnpooledByteBufAllocator.DEFAULT, protocol, "Steve", PLAYER);
        assertThat(Wire.readVarInt(packet)).isEqualTo(VanillaLogin.LOGIN_SUCCESS_ID);
        assertThat(new UUID(packet.readLong(), packet.readLong())).isEqualTo(PLAYER);
        assertThat(Wire.readString(packet)).isEqualTo("Steve");
        assertThat(Wire.readVarInt(packet)).isZero(); // no properties
        packet.skipBytes(16); // the session id
        return packet;
    }

    @Test
    void endsWithNoConnectionOptionsFrom264() {
        ByteBuf packet = readUpToSession(778);
        assertThat(packet.readableBytes()).isEqualTo(1);
        assertThat(packet.readByte()).isZero();
        packet.release();
    }

    @Test
    void endsAtTheSessionIdBefore264() {
        ByteBuf packet = readUpToSession(777);
        assertThat(packet.readableBytes()).isZero();
        packet.release();
    }
}
