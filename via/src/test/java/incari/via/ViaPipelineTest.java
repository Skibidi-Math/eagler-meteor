package incari.via;

import static org.assertj.core.api.Assertions.assertThat;

import com.viaversion.viaversion.api.Via;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.File;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.io.TempDir;

/** Via between a 26.4 game and servers of other versions, in a pipeline shaped like the game's. */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ViaPipelineTest {

    private static final int GAME = 778;

    @TempDir
    static File folder;

    @BeforeAll
    static void configure() {
        IncariVia.configure(folder, GAME);
    }

    /**
     * A first start that failed right after {@code Via.init} (out of memory, say) left Via holding
     * a manager; the next join must carry on with it, not fail with "ViaManager is already set".
     * First: Via is started once per JVM.
     */
    @Test
    @Order(1)
    void finishesAStartThatFailedPartway() {
        assertThat(Via.isLoaded()).isFalse();
        Via.init(IncariVia.newManager());

        IncariVia.load(47);

        assertThat(Via.getManager().isInitialized()).isTrue();
        assertThat(Via.getManager().getProtocolManager().hasLoadedMappings()).isTrue();
    }

    @Test
    void knowsTheReleasesItCanJoin() {
        assertThat(IncariVia.supports(47)).isTrue();
        assertThat(IncariVia.supports(340)).isTrue();
        assertThat(IncariVia.supports(GAME)).isTrue();
        assertThat(IncariVia.supports(5)).isFalse(); // 1.7: ViaVersion starts at 1.8
        assertThat(IncariVia.versionName(47)).isEqualTo("1.8.x");
        assertThat(IncariVia.versionName(765)).isEqualTo("1.20.3-1.20.4");
        assertThat(IncariVia.releases().get(0).protocol()).isGreaterThanOrEqualTo(GAME);
    }

    @Test
    void readsVersionsNamedInWords() {
        assertThat(IncariVia.protocolNamed("1.8.8")).isEqualTo(47);
        assertThat(IncariVia.protocolNamed("1.8.x")).isEqualTo(47);
        assertThat(IncariVia.protocolNamed("1.12.2")).isEqualTo(340);
        assertThat(IncariVia.protocolNamed("1.20.4")).isEqualTo(765);
        // The newest 1.20 release, not 1.20 itself.
        assertThat(IncariVia.protocolNamed("1.20.x")).isGreaterThan(765);
        assertThat(IncariVia.protocolNamed("1.7.10")).isEqualTo(-1);
        assertThat(IncariVia.protocolNamed("banana")).isEqualTo(-1);
    }

    @Test
    void takesTheGameToA18Server() {
        IncariVia.load(47);
        List<ByteBuf> game = new ArrayList<>();
        EmbeddedChannel channel = channel(game);
        ViaPipeline.install(channel, 47, "splitter", "prepender");

        UUID uuid = UUID.nameUUIDFromBytes("OfflinePlayer:Steve".getBytes(StandardCharsets.UTF_8));
        ByteBuf handshake = Unpooled.buffer();
        writeVarInt(handshake, 0x00);
        writeVarInt(handshake, GAME);
        writeString(handshake, "localhost");
        handshake.writeShort(25565);
        writeVarInt(handshake, 2);
        ByteBuf hello = Unpooled.buffer();
        writeVarInt(hello, 0x00);
        writeString(hello, "Steve");
        hello.writeLong(uuid.getMostSignificantBits());
        hello.writeLong(uuid.getLeastSignificantBits());
        channel.writeOutbound(handshake, hello);

        ByteBuf sentHandshake = channel.readOutbound();
        assertThat(readVarInt(sentHandshake)).isEqualTo(0x00);
        assertThat(readVarInt(sentHandshake)).isEqualTo(47);
        ByteBuf sentHello = channel.readOutbound();
        assertThat(readVarInt(sentHello)).isEqualTo(0x00);
        assertThat(readString(sentHello)).isEqualTo("Steve");
        assertThat(sentHello.isReadable()).isFalse(); // 1.8's Login Start is the name alone

        // 1.8's Login Success names the UUID as a string; the game gets 26.4's layout.
        ByteBuf success = Unpooled.buffer();
        writeVarInt(success, 0x02);
        writeString(success, uuid.toString());
        writeString(success, "Steve");
        channel.writeInbound(success);

        assertThat(game).hasSize(1);
        ByteBuf translated = game.get(0);
        assertThat(readVarInt(translated)).isEqualTo(0x02);
        assertThat(new UUID(translated.readLong(), translated.readLong())).isEqualTo(uuid);
        assertThat(readString(translated)).isEqualTo("Steve");
        assertThat(readVarInt(translated)).isZero(); // properties
        translated.skipBytes(16); // 26.2's session id
        assertThat(translated.readByte()).isZero(); // 26.4's login options
        assertThat(translated.isReadable()).isFalse();
    }

    @Test
    void dropsWhatA18ServerHasNoUseFor() {
        IncariVia.load(47);
        List<ByteBuf> game = new ArrayList<>();
        EmbeddedChannel channel = channel(game);
        ViaPipeline.install(channel, 47, "splitter", "prepender");
        UUID uuid = UUID.nameUUIDFromBytes("OfflinePlayer:Alex".getBytes(StandardCharsets.UTF_8));
        ByteBuf handshake = Unpooled.buffer();
        writeVarInt(handshake, 0x00);
        writeVarInt(handshake, GAME);
        writeString(handshake, "localhost");
        handshake.writeShort(25565);
        writeVarInt(handshake, 2);
        ByteBuf hello = Unpooled.buffer();
        writeVarInt(hello, 0x00);
        writeString(hello, "Alex");
        hello.writeLong(uuid.getMostSignificantBits());
        hello.writeLong(uuid.getLeastSignificantBits());
        channel.writeOutbound(handshake, hello);
        ByteBuf sentHandshake = channel.readOutbound();
        ByteBuf sentHello = channel.readOutbound();
        sentHandshake.release();
        sentHello.release();
        ByteBuf success = Unpooled.buffer();
        writeVarInt(success, 0x02);
        writeString(success, uuid.toString());
        writeString(success, "Alex");
        channel.writeInbound(success);
        game.forEach(ByteBuf::release);

        // The game acknowledges the login, which 1.8 has no packet for: Via drops it, the write
        // succeeds, and nothing reaches the server.
        ByteBuf acknowledged = Unpooled.buffer();
        writeVarInt(acknowledged, 0x03);
        ChannelFuture write = channel.writeAndFlush(acknowledged);

        assertThat(write.isSuccess()).isTrue();
        Object sent = channel.readOutbound();
        assertThat(sent).isNull();
        // Every buffer the pipeline was handed is released, as Netty's codecs release them.
        assertThat(handshake.refCnt()).isZero();
        assertThat(hello.refCnt()).isZero();
        assertThat(success.refCnt()).isZero();
        assertThat(acknowledged.refCnt()).isZero();
    }

    /**
     * An online-mode server older than 26.4 asks for the old key exchange, which the 26.4 game
     * doesn't speak: Via answers it after the session server has the join, then encrypts both ways.
     */
    @Test
    void logsInToAnOldOnlineModeServer() throws Exception {
        IncariVia.load(765);
        List<String> hashes = new ArrayList<>();
        IncariVia.sessionJoins(
                hash -> {
                    hashes.add(hash);
                    return null;
                },
                Runnable::run);
        List<ByteBuf> game = new ArrayList<>();
        EmbeddedChannel channel = channel(game);
        ViaPipeline.install(channel, 765, "splitter", "prepender");
        UUID uuid = UUID.nameUUIDFromBytes("Notch".getBytes(StandardCharsets.UTF_8));
        startLogin(channel, "Notch", uuid);
        KeyPair server = rsaKeyPair();
        byte[] token = {1, 2, 3, 4};

        channel.writeInbound(encryptionRequest(server, token));
        channel.runPendingTasks();

        assertThat(game).isEmpty(); // Via answered the server itself
        ByteBuf response = channel.readOutbound();
        assertThat(readVarInt(response)).isEqualTo(0x01); // 1.20.4's Encryption Response
        byte[] secret = rsa(Cipher.DECRYPT_MODE, server, readBytes(response));
        assertThat(rsa(Cipher.DECRYPT_MODE, server, readBytes(response))).isEqualTo(token);
        assertThat(response.isReadable()).isFalse();
        // The hash the server checks the session server for: Mojang's, over the id, secret and key.
        MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
        sha1.update(secret);
        sha1.update(server.getPublic().getEncoded());
        assertThat(hashes).containsExactly(new BigInteger(sha1.digest()).toString(16));

        // From here on both ways are AES/CFB8 with the secret as key and IV.
        SecretKeySpec key = new SecretKeySpec(secret, "AES");
        Cipher fromServer = Cipher.getInstance("AES/CFB8/NoPadding");
        fromServer.init(Cipher.ENCRYPT_MODE, key, new IvParameterSpec(secret));
        ByteBuf success = Unpooled.buffer();
        writeVarInt(success, 0x02);
        success.writeLong(uuid.getMostSignificantBits());
        success.writeLong(uuid.getLeastSignificantBits());
        writeString(success, "Notch");
        writeVarInt(success, 0); // properties
        channel.writeInbound(Unpooled.wrappedBuffer(fromServer.update(ByteBufUtil.getBytes(success))));
        assertThat(game).hasSize(1);
        assertThat(readVarInt(game.get(0))).isEqualTo(0x02);
        assertThat(new UUID(game.get(0).readLong(), game.get(0).readLong())).isEqualTo(uuid);

        ByteBuf acknowledged = Unpooled.buffer();
        writeVarInt(acknowledged, 0x03);
        assertThat(channel.writeAndFlush(acknowledged).isSuccess()).isTrue();
        Cipher toServer = Cipher.getInstance("AES/CFB8/NoPadding");
        toServer.init(Cipher.DECRYPT_MODE, key, new IvParameterSpec(secret));
        ByteBuf sent = channel.readOutbound();
        assertThat(toServer.update(ByteBufUtil.getBytes(sent))).containsExactly(0x03);
    }

    /** A failed session join ends the login with its reason, and the server hears nothing. */
    @Test
    void saysWhyAnOnlineModeLoginFailed() throws Exception {
        IncariVia.load(765);
        IncariVia.sessionJoins(hash -> "Sign in with Microsoft first", Runnable::run);
        List<ByteBuf> game = new ArrayList<>();
        EmbeddedChannel channel = channel(game);
        ViaPipeline.install(channel, 765, "splitter", "prepender");
        startLogin(channel, "Jeb", UUID.nameUUIDFromBytes("Jeb".getBytes(StandardCharsets.UTF_8)));

        channel.writeInbound(encryptionRequest(rsaKeyPair(), new byte[] {9}));
        channel.runPendingTasks();

        Object answer = channel.readOutbound();
        assertThat(answer).isNull();
        assertThat(game).hasSize(1);
        ByteBuf disconnect = game.get(0);
        assertThat(readVarInt(disconnect)).isEqualTo(0x00); // Login Disconnect
        assertThat(readString(disconnect)).contains("Sign in with Microsoft first");
    }

    /** The handshake and Login Start the game sends; the server's copies are read and dropped. */
    private static void startLogin(EmbeddedChannel channel, String name, UUID uuid) {
        ByteBuf handshake = Unpooled.buffer();
        writeVarInt(handshake, 0x00);
        writeVarInt(handshake, GAME);
        writeString(handshake, "localhost");
        handshake.writeShort(25565);
        writeVarInt(handshake, 2);
        ByteBuf hello = Unpooled.buffer();
        writeVarInt(hello, 0x00);
        writeString(hello, name);
        hello.writeLong(uuid.getMostSignificantBits());
        hello.writeLong(uuid.getLeastSignificantBits());
        channel.writeOutbound(handshake, hello);
        for (Object sent; (sent = channel.readOutbound()) != null; ) {
            ((ByteBuf) sent).release();
        }
    }

    /** 1.20.4's Encryption Request, as a vanilla online-mode server sends it (no server id). */
    private static ByteBuf encryptionRequest(KeyPair server, byte[] token) {
        ByteBuf request = Unpooled.buffer();
        writeVarInt(request, 0x01);
        writeString(request, "");
        writeBytes(request, server.getPublic().getEncoded());
        writeBytes(request, token);
        return request;
    }

    private static KeyPair rsaKeyPair() throws GeneralSecurityException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    private static byte[] rsa(int mode, KeyPair server, byte[] data) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("RSA");
        cipher.init(mode, mode == Cipher.DECRYPT_MODE ? server.getPrivate() : server.getPublic());
        return cipher.doFinal(data);
    }

    private static void writeBytes(ByteBuf out, byte[] bytes) {
        writeVarInt(out, bytes.length);
        out.writeBytes(bytes);
    }

    private static byte[] readBytes(ByteBuf in) {
        byte[] bytes = new byte[readVarInt(in)];
        in.readBytes(bytes);
        return bytes;
    }

    /** "splitter" and "prepender" stand in for the game's framing; the tail is the game. */
    private static EmbeddedChannel channel(List<ByteBuf> game) {
        EmbeddedChannel channel = new EmbeddedChannel();
        channel.pipeline().addLast("splitter", new ChannelInboundHandlerAdapter());
        channel.pipeline().addLast("prepender", new ChannelDuplexHandler());
        channel.pipeline().addLast("game", new ChannelInboundHandlerAdapter() {
            @Override
            public void channelRead(ChannelHandlerContext ctx, Object msg) {
                game.add((ByteBuf) msg);
            }
        });
        return channel;
    }

    private static void writeVarInt(ByteBuf out, int value) {
        while ((value & ~0x7F) != 0) {
            out.writeByte((value & 0x7F) | 0x80);
            value >>>= 7;
        }
        out.writeByte(value);
    }

    private static int readVarInt(ByteBuf in) {
        int value = 0;
        for (int shift = 0; ; shift += 7) {
            byte b = in.readByte();
            value |= (b & 0x7F) << shift;
            if ((b & 0x80) == 0) {
                return value;
            }
        }
    }

    private static void writeString(ByteBuf out, String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        writeVarInt(out, bytes.length);
        out.writeBytes(bytes);
    }

    private static String readString(ByteBuf in) {
        int length = readVarInt(in);
        String value = in.toString(in.readerIndex(), length, StandardCharsets.UTF_8);
        in.skipBytes(length);
        return value;
    }
}
