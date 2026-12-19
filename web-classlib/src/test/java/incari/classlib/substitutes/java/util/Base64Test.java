package incari.classlib.substitutes.java.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** Checks {@link TBase64} against the JDK's {@link Base64}. */
class Base64Test {

    /** Mojang's chat key as {@code /player/certificates} returns it: PEM, lines of 76. */
    private static String pem(byte[] key) {
        return "-----BEGIN RSA PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(76, "\n".getBytes(StandardCharsets.UTF_8))
                        .encodeToString(key)
                + "\n-----END RSA PRIVATE KEY-----\n";
    }

    @Test
    void mimeDecoderReadsThePemTheGameCutsOut() {
        byte[] key = new byte[1218];
        new Random(3).nextBytes(key);
        String pem = pem(key);
        // As the game's SigningCryptoUtils cuts it: from after the header to one past the footer's start.
        int begin = pem.indexOf("-----BEGIN RSA PRIVATE KEY-----") + "-----BEGIN RSA PRIVATE KEY-----".length();
        int end = pem.indexOf("-----END RSA PRIVATE KEY-----", begin);
        String cut = pem.substring(begin, end + 1);

        assertThat(TBase64.getMimeDecoder().decode(cut)).isEqualTo(key);
        assertThat(TBase64.getMimeDecoder().decode(cut))
                .isEqualTo(Base64.getMimeDecoder().decode(cut));
        assertThatThrownBy(() -> TBase64.getDecoder().decode(cut)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void encodersMatchTheJdk() {
        Random random = new Random(11);
        byte[] separator = "\n".getBytes(StandardCharsets.UTF_8);
        for (int length = 0; length < 300; length++) {
            byte[] data = new byte[length];
            random.nextBytes(data);
            assertThat(TBase64.getEncoder().encode(data))
                    .isEqualTo(Base64.getEncoder().encode(data));
            assertThat(TBase64.getUrlEncoder().encodeToString(data))
                    .isEqualTo(Base64.getUrlEncoder().encodeToString(data));
            assertThat(TBase64.getEncoder().withoutPadding().encodeToString(data))
                    .isEqualTo(Base64.getEncoder().withoutPadding().encodeToString(data));
            assertThat(TBase64.getMimeEncoder().encodeToString(data))
                    .isEqualTo(Base64.getMimeEncoder().encodeToString(data));
            assertThat(TBase64.getMimeEncoder(76, separator).encodeToString(data))
                    .isEqualTo(Base64.getMimeEncoder(76, separator).encodeToString(data));
            assertThat(TBase64.getMimeEncoder(10, separator).withoutPadding().encodeToString(data))
                    .isEqualTo(Base64.getMimeEncoder(10, separator)
                            .withoutPadding()
                            .encodeToString(data));
        }
    }

    @Test
    void decodersMatchTheJdk() {
        Random random = new Random(5);
        for (int length = 0; length < 300; length++) {
            byte[] data = new byte[length];
            random.nextBytes(data);
            String basic = Base64.getEncoder().encodeToString(data);
            String unpadded = Base64.getEncoder().withoutPadding().encodeToString(data);
            String url = Base64.getUrlEncoder().encodeToString(data);
            String mime = Base64.getMimeEncoder().encodeToString(data);
            assertThat(TBase64.getDecoder().decode(basic)).isEqualTo(data);
            assertThat(TBase64.getDecoder().decode(unpadded)).isEqualTo(data);
            assertThat(TBase64.getUrlDecoder().decode(url)).isEqualTo(data);
            assertThat(TBase64.getMimeDecoder().decode(mime)).isEqualTo(data);
            assertThat(TBase64.getMimeDecoder().decode(basic)).isEqualTo(data);
        }
    }

    @Test
    void refusesWhatTheJdkRefuses() {
        String[] bad = {"A", "AB=", "A===", "=", "AB=C", "ABC=D", "AB CD", "ABCD=", "AB*D", "AB-D"};
        for (String text : bad) {
            assertThatThrownBy(() -> Base64.getDecoder().decode(text))
                    .as(text)
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> TBase64.getDecoder().decode(text))
                    .as(text)
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void mimeSkipsWhatTheJdkSkips() {
        String[] texts = {"AB\r\nCD", "-AB-CD-", "QUJD\n", "QQ==\r\n", "QQ==-", "QUI=\n-", "  QU JD  "};
        for (String text : texts) {
            assertThat(TBase64.getMimeDecoder().decode(text))
                    .as(text)
                    .isEqualTo(Base64.getMimeDecoder().decode(text));
        }
        assertThatThrownBy(() -> TBase64.getMimeDecoder().decode("QQ==QQ"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void mimeLinesAreWholeUnitsAndSeparatorsAreChecked() {
        byte[] data = new byte[100];
        new Random(1).nextBytes(data);
        byte[] crlf = {'\r', '\n'};
        assertThat(TBase64.getMimeEncoder(7, crlf).encodeToString(data))
                .isEqualTo(Base64.getMimeEncoder(7, crlf).encodeToString(data));
        assertThat(TBase64.getMimeEncoder(3, crlf).encodeToString(data))
                .isEqualTo(Base64.getMimeEncoder(3, crlf).encodeToString(data));
        assertThatThrownBy(() -> TBase64.getMimeEncoder(76, new byte[] {'A'}))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void buffersAndArraysMatchTheJdk() {
        byte[] data = "the quick brown fox".getBytes(StandardCharsets.UTF_8);
        ByteBuffer encoded = TBase64.getEncoder().encode(ByteBuffer.wrap(data));
        assertThat(encoded).isEqualTo(Base64.getEncoder().encode(ByteBuffer.wrap(data)));
        assertThat(TBase64.getDecoder().decode(encoded)).isEqualTo(ByteBuffer.wrap(data));

        byte[] dst = new byte[40];
        int n = TBase64.getEncoder().encode(data, dst);
        assertThat(new String(dst, 0, n, StandardCharsets.ISO_8859_1))
                .isEqualTo(Base64.getEncoder().encodeToString(data));
        assertThatThrownBy(() -> TBase64.getEncoder().encode(data, new byte[3]))
                .isInstanceOf(IllegalArgumentException.class);

        ByteBuffer bad = ByteBuffer.wrap("AB*D".getBytes(StandardCharsets.ISO_8859_1));
        assertThatThrownBy(() -> TBase64.getDecoder().decode(bad)).isInstanceOf(IllegalArgumentException.class);
        assertThat(bad.position()).isZero();
    }

    @Test
    void streamsMatchTheJdk() throws IOException {
        byte[] data = new byte[1000];
        new Random(9).nextBytes(data);
        ByteArrayOutputStream ours = new ByteArrayOutputStream();
        try (OutputStream out = TBase64.getMimeEncoder().wrap(ours)) {
            for (int i = 0; i < data.length; i += 7) {
                out.write(data, i, Math.min(7, data.length - i));
            }
        }
        assertThat(ours.toByteArray()).isEqualTo(Base64.getMimeEncoder().encode(data));

        try (InputStream in = TBase64.getMimeDecoder().wrap(new ByteArrayInputStream(ours.toByteArray()))) {
            assertThat(in.readAllBytes()).isEqualTo(data);
        }
    }
}
