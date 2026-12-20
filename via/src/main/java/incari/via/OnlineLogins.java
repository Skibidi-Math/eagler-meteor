package incari.via;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.base.ClientboundLoginPackets;
import com.viaversion.viaversion.protocols.v26_3to26_4.Protocol26_3To26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.crypto.ConnectionCiphers;
import com.viaversion.viaversion.protocols.v26_3to26_4.crypto.LegacyEncryption;
import com.viaversion.viaversion.protocols.v26_3to26_4.provider.LegacyKeyExchangeProvider;
import com.viaversion.viaversion.util.ComponentUtil;
import io.netty.channel.Channel;
import java.security.GeneralSecurityException;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.crypto.Cipher;
import org.jspecify.annotations.Nullable;

/**
 * Logs in to online-mode servers older than 26.4. Those still use the old key exchange (RSA, then
 * AES/CFB8), which the 26.4 game no longer speaks, so Via answers the server itself on the client's
 * behalf and only hands this step out: telling Mojang's session server about the join, then
 * answering the server and encrypting the connection from there on. Via's default refuses
 * ("This platform does not support joining online mode servers older than 26.4").
 */
final class OnlineLogins implements LegacyKeyExchangeProvider {

    private static final Logger LOGGER = Logger.getLogger("Via");

    /** On the connection's event loop, as the server's request comes in. */
    @Override
    public void handleKeyExchange(UserConnection user, LegacyKeyExchange exchange) {
        Channel channel = user.getChannel();
        if (channel == null) {
            throw new IllegalStateException("Via's connection has no channel");
        }
        if (!exchange.shouldAuthenticate()) {
            // Encrypted but not checked (some proxies): nothing to tell the session server.
            finish(user, channel, exchange);
            return;
        }
        SessionJoin session = IncariVia.sessionJoin();
        Executor executor = IncariVia.joinExecutor();
        if (session == null || executor == null) {
            refuse(user, "This client can't sign in to online-mode servers through Via");
            return;
        }
        try {
            // The session server is a web request: never on the event loop, which must not block.
            executor.execute(() -> {
                String failure = joinSafely(session, exchange.serverHash());
                channel.eventLoop().execute(() -> {
                    if (!channel.isActive()) {
                        return; // The player gave up while the session server answered.
                    }
                    if (failure != null) {
                        refuse(user, failure);
                    } else {
                        finish(user, channel, exchange);
                    }
                });
            });
        } catch (RejectedExecutionException e) {
            refuse(user, "The game is shutting down");
        }
    }

    private static @Nullable String joinSafely(SessionJoin session, String serverHash) {
        try {
            return session.join(serverHash);
        } catch (RuntimeException e) {
            LOGGER.log(Level.WARNING, "Joining through the session server failed", e);
            return "Joining failed: " + e;
        }
    }

    /**
     * Answers the server, then encrypts both ways. Same event-loop task: a client-side connection
     * writes the answer through the pipeline at once, so it leaves unencrypted, and nothing the
     * server sends after it (all encrypted) can be read before the decryption is in place.
     */
    private static void finish(UserConnection user, Channel channel, LegacyKeyExchange exchange) {
        Cipher decrypt;
        Cipher encrypt;
        try {
            decrypt = LegacyEncryption.cipher(Cipher.DECRYPT_MODE, exchange.secretKey());
            encrypt = LegacyEncryption.cipher(Cipher.ENCRYPT_MODE, exchange.secretKey());
        } catch (GeneralSecurityException e) {
            LOGGER.log(Level.WARNING, "Couldn't set up the server's encryption", e);
            refuse(user, "Couldn't set up the server's encryption: " + e.getMessage());
            return;
        }
        exchange.sendResponse();
        ConnectionCiphers.add(channel.pipeline(), decrypt, encrypt);
    }

    /** Tells the game the login failed, and why: it disconnects and shows the reason. */
    private static void refuse(UserConnection user, String reason) {
        try {
            PacketWrapper disconnect = PacketWrapper.create(ClientboundLoginPackets.LOGIN_DISCONNECT, user);
            disconnect.write(Types.COMPONENT, ComponentUtil.plainToJson(reason));
            disconnect.send(Protocol26_3To26_4.class);
        } catch (RuntimeException e) {
            LOGGER.log(Level.WARNING, "Couldn't tell the game why the login failed: " + reason, e);
            Channel channel = user.getChannel();
            if (channel != null) {
                var _ = channel.close();
            }
        }
    }
}
