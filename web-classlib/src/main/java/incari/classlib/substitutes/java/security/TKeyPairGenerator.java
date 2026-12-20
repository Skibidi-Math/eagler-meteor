package incari.classlib.substitutes.java.security;

import incari.classlib.security.XdhPrivateKey;
import incari.classlib.security.XdhPublicKey;
import incari.classlib.substitutes.java.security.spec.TAlgorithmParameterSpec;
import incari.classlib.substitutes.java.security.spec.TNamedParameterSpec;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Locale;
import org.bouncycastle.crypto.AsymmetricCipherKeyPair;
import org.bouncycastle.crypto.generators.X25519KeyPairGenerator;
import org.bouncycastle.crypto.params.X25519KeyGenerationParameters;
import org.bouncycastle.crypto.params.X25519PrivateKeyParameters;
import org.bouncycastle.crypto.params.X25519PublicKeyParameters;

/**
 * {@code java.security.KeyPairGenerator}, which TeaVM lacks, for X25519 only: the key pair 26.4's
 * login key exchange makes per connection, from the browser's {@code crypto.getRandomValues}
 * through TeaVM's {@code SecureRandom} (ADR 0070).
 */
public class TKeyPairGenerator {

    private SecureRandom random = new SecureRandom();

    private TKeyPairGenerator() {}

    public static TKeyPairGenerator getInstance(String algorithm) throws NoSuchAlgorithmException {
        String name = algorithm.toUpperCase(Locale.ROOT);
        if (!name.equals("XDH") && !name.equals("X25519")) {
            throw new NoSuchAlgorithmException(algorithm + " KeyPairGenerator not available");
        }
        return new TKeyPairGenerator();
    }

    public String getAlgorithm() {
        return "XDH";
    }

    public void initialize(TAlgorithmParameterSpec params) throws TInvalidAlgorithmParameterException {
        initialize(params, random);
    }

    public void initialize(TAlgorithmParameterSpec params, SecureRandom random)
            throws TInvalidAlgorithmParameterException {
        if (!TNamedParameterSpec.isX25519(params)) {
            throw new TInvalidAlgorithmParameterException("Only X25519");
        }
        this.random = random;
    }

    public void initialize(int keysize, SecureRandom random) {
        if (keysize != 255) {
            throw new IllegalArgumentException("Only X25519 (255 bits)");
        }
        this.random = random;
    }

    public TKeyPair generateKeyPair() {
        X25519KeyPairGenerator generator = new X25519KeyPairGenerator();
        generator.init(new X25519KeyGenerationParameters(random));
        AsymmetricCipherKeyPair pair = generator.generateKeyPair();
        return new TKeyPair(
                new XdhPublicKey((X25519PublicKeyParameters) pair.getPublic()),
                new XdhPrivateKey((X25519PrivateKeyParameters) pair.getPrivate()));
    }

    public final TKeyPair genKeyPair() {
        return generateKeyPair();
    }
}
