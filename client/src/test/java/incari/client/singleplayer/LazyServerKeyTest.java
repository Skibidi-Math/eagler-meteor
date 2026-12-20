package incari.client.singleplayer;

import static org.assertj.core.api.Assertions.assertThat;

import incari.client.testing.TestPlatform;
import io.netty.channel.DefaultChannelId;
import java.lang.reflect.Field;
import java.security.SecureRandom;
import net.minecraft.util.crypto.SessionKeyExchange;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The server makes its X25519 key pair on the first remote login, not when it starts: the browser's
 * server worker never authenticates, and key generation there runs in WebAssembly.
 */
class LazyServerKeyTest {

    @BeforeAll
    static void platform() {
        TestPlatform.install();
    }

    private static Object keyPair(SessionKeyExchange.ServerSideFactory factory) throws Exception {
        Field field = SessionKeyExchange.ServerSideFactory.class.getDeclaredField("keyPair");
        field.setAccessible(true);
        return field.get(factory);
    }

    @Test
    void noKeyPairUntilAClientNeedsOne() throws Exception {
        var factory = new SessionKeyExchange.ServerSideFactory(new SecureRandom(), 60_000L);
        assertThat(keyPair(factory)).isNull();

        SessionKeyExchange first = factory.createServerSide(DefaultChannelId.newInstance(), "server", 1, true);
        assertThat(first.publicKey()).isNotNull();
        assertThat(keyPair(factory)).isNotNull();

        // Within the rekey interval the next client gets the same key, as before.
        SessionKeyExchange second = factory.createServerSide(DefaultChannelId.newInstance(), "server", 1, true);
        assertThat(second.publicKey()).isEqualTo(first.publicKey());
    }

    @Test
    void zeroIntervalStillRekeysEachClient() {
        var factory = new SessionKeyExchange.ServerSideFactory(new SecureRandom(), 0L);
        SessionKeyExchange first = factory.createServerSide(DefaultChannelId.newInstance(), "server", 1, true);
        SessionKeyExchange second = factory.createServerSide(DefaultChannelId.newInstance(), "server", 1, true);
        assertThat(second.publicKey()).isNotEqualTo(first.publicKey());
    }
}
