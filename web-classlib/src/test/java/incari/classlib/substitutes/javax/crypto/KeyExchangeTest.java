package incari.classlib.substitutes.javax.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import incari.classlib.substitutes.java.security.TInvalidKeyException;
import incari.classlib.substitutes.java.security.TKeyFactory;
import incari.classlib.substitutes.java.security.TKeyPair;
import incari.classlib.substitutes.java.security.TKeyPairGenerator;
import incari.classlib.substitutes.java.security.TPublicKey;
import incari.classlib.substitutes.java.security.spec.TNamedParameterSpec;
import incari.classlib.substitutes.java.security.spec.TX509EncodedKeySpec;
import incari.classlib.substitutes.javax.crypto.spec.THKDFParameterSpec;
import incari.classlib.substitutes.javax.crypto.spec.TSecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.spec.NamedParameterSpec;
import java.security.spec.X509EncodedKeySpec;
import javax.crypto.KDF;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.HKDFParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;

/**
 * The browser build's X25519, HKDF-SHA256 and HmacSHA256 against the JDK's, used as 26.4's login
 * key exchange uses them: the server's key read from its X.509 encoding, a key pair made per
 * connection, the shared secret, four keys expanded from one extract, and the signatures.
 */
class KeyExchangeTest {

    private static final SecureRandom RANDOM = new SecureRandom();

    private static KeyPair jdkPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("XDH");
        generator.initialize(NamedParameterSpec.X25519, RANDOM);
        return generator.generateKeyPair();
    }

    private static TKeyPair ownPair() throws Exception {
        TKeyPairGenerator generator = TKeyPairGenerator.getInstance("XDH");
        generator.initialize(TNamedParameterSpec.X25519, RANDOM);
        return generator.generateKeyPair();
    }

    @Test
    void readsTheJdksKeysAndWritesKeysTheJdkReads() throws Exception {
        PublicKey jdk = jdkPair().getPublic();
        TPublicKey read = TKeyFactory.getInstance("XDH").generatePublic(new TX509EncodedKeySpec(jdk.getEncoded()));
        assertThat(read.getEncoded()).isEqualTo(jdk.getEncoded());
        assertThat(read.getAlgorithm()).isEqualTo(jdk.getAlgorithm());
        assertThat(read.getFormat()).isEqualTo(jdk.getFormat());
        assertThat(((TNamedParameterSpec) read.getParams()).getName())
                .isEqualTo(((NamedParameterSpec) jdk.getParams()).getName());

        TPublicKey own = ownPair().getPublic();
        PublicKey back = KeyFactory.getInstance("XDH").generatePublic(new X509EncodedKeySpec(own.getEncoded()));
        assertThat(back.getEncoded()).isEqualTo(own.getEncoded());
    }

    @Test
    void agreesOnTheJdksSecret() throws Exception {
        KeyPair server = jdkPair();
        TKeyPair client = ownPair();
        TPublicKey serverKey = TKeyFactory.getInstance("XDH")
                .generatePublic(new TX509EncodedKeySpec(server.getPublic().getEncoded()));

        TKeyAgreement own = TKeyAgreement.getInstance("XDH");
        own.init(client.getPrivate(), TNamedParameterSpec.X25519);
        own.doPhase(serverKey, true);
        byte[] ownSecret = own.generateSecret();

        KeyAgreement jdk = KeyAgreement.getInstance("XDH");
        jdk.init(server.getPrivate(), NamedParameterSpec.X25519);
        jdk.doPhase(
                KeyFactory.getInstance("XDH")
                        .generatePublic(
                                new X509EncodedKeySpec(client.getPublic().getEncoded())),
                true);
        assertThat(ownSecret).hasSize(32).isEqualTo(jdk.generateSecret());
    }

    @Test
    void refusesAKeyThatMakesNoSecret() throws Exception {
        // The all-zero point: a small-order key a hostile server could send.
        byte[] encoded = jdkPair().getPublic().getEncoded();
        java.util.Arrays.fill(encoded, encoded.length - 32, encoded.length, (byte) 0);
        TPublicKey zero = TKeyFactory.getInstance("XDH").generatePublic(new TX509EncodedKeySpec(encoded));
        TKeyAgreement agreement = TKeyAgreement.getInstance("XDH");
        agreement.init(ownPair().getPrivate());
        assertThatThrownBy(() -> agreement.doPhase(zero, true)).isInstanceOf(TInvalidKeyException.class);
    }

    @Test
    void derivesTheJdksKeys() throws Exception {
        byte[] secret = new byte[32];
        RANDOM.nextBytes(secret);
        byte[] salt = {1, 2, 3, 4, 5, 6, 7, 8};
        byte[] constant = new byte[24];
        RANDOM.nextBytes(constant);

        THKDFParameterSpec.Builder own =
                THKDFParameterSpec.ofExtract().addIKM(secret).addSalt(salt).addSalt(constant);
        HKDFParameterSpec.Builder jdk =
                HKDFParameterSpec.ofExtract().addIKM(secret).addSalt(salt).addSalt(constant);
        TKDF ownKdf = TKDF.getInstance("HKDF-SHA256");
        KDF jdkKdf = KDF.getInstance("HKDF-SHA256");
        for (String info : new String[] {"a_to_b;a=server;b=Steve;protocol=1", "authenticate;a=server;b=Steve"}) {
            byte[] bytes = info.getBytes(StandardCharsets.UTF_8);
            for (int length : new int[] {16, 32}) {
                TSecretKey ownKey = ownKdf.deriveKey("AES", own.thenExpand(bytes, length));
                assertThat(ownKey.getEncoded())
                        .isEqualTo(jdkKdf.deriveKey("AES", jdk.thenExpand(bytes, length))
                                .getEncoded());
                assertThat(ownKey.getAlgorithm()).isEqualTo("AES");
            }
        }
        assertThat(ownKdf.deriveData(own.extractOnly())).isEqualTo(jdkKdf.deriveData(jdk.extractOnly()));
    }

    @Test
    void signsAsTheJdk() throws Exception {
        byte[] key = new byte[32];
        RANDOM.nextBytes(key);
        byte[] data = "server+Steve".getBytes(StandardCharsets.UTF_8);

        TMac own = TMac.getInstance("HmacSHA256");
        own.init(new TSecretKeySpec(key, "HmacSHA256"));
        own.update(data);
        own.update((byte) 43);
        own.update(data, 2, 5);

        Mac jdk = Mac.getInstance("HmacSHA256");
        jdk.init(new SecretKeySpec(key, "HmacSHA256"));
        jdk.update(data);
        jdk.update((byte) 43);
        jdk.update(data, 2, 5);
        assertThat(own.doFinal()).isEqualTo(jdk.doFinal());
    }

    @Test
    void namesOnlyWhatItHas() {
        assertThatThrownBy(() -> TKeyAgreement.getInstance("ECDH")).isInstanceOf(NoSuchAlgorithmException.class);
        assertThatThrownBy(() -> TMac.getInstance("HmacSHA1")).isInstanceOf(NoSuchAlgorithmException.class);
        assertThatThrownBy(() -> TKDF.getInstance("HKDF-SHA512")).isInstanceOf(NoSuchAlgorithmException.class);
        assertThatThrownBy(() -> TKeyPairGenerator.getInstance("EC")).isInstanceOf(NoSuchAlgorithmException.class);
    }
}
