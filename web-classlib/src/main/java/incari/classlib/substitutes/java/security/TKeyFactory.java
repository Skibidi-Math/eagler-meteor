package incari.classlib.substitutes.java.security;

import incari.classlib.security.RsaPrivateKey;
import incari.classlib.security.RsaPublicKey;
import incari.classlib.security.XdhPublicKey;
import incari.classlib.substitutes.java.security.spec.TInvalidKeySpecException;
import incari.classlib.substitutes.java.security.spec.TKeySpec;
import incari.classlib.substitutes.java.security.spec.TPKCS8EncodedKeySpec;
import incari.classlib.substitutes.java.security.spec.TX509EncodedKeySpec;
import java.io.IOException;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import org.bouncycastle.asn1.pkcs.PKCSObjectIdentifiers;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.asn1.pkcs.RSAPublicKey;
import org.bouncycastle.asn1.x509.SubjectPublicKeyInfo;
import org.bouncycastle.crypto.params.AsymmetricKeyParameter;
import org.bouncycastle.crypto.params.RSAKeyParameters;
import org.bouncycastle.crypto.util.PrivateKeyFactory;
import org.bouncycastle.crypto.util.PublicKeyFactory;

/**
 * {@code java.security.KeyFactory}, which TeaVM lacks, for RSA and X25519 (ADR 0070): the
 * chat-signing key Mojang issues (PKCS#8), and a server's public key from the login handshake
 * (X.509; X25519 since 26.4, whose packet codecs ask for this factory as they load), parsed with
 * Bouncy Castle.
 */
public class TKeyFactory {

    /**
     * The largest modulus and public exponent read. A server's key arrives before anything checks
     * it, and reading a key tests its modulus for primality: a hostile server's huge key would
     * freeze the page. The JDK caps exponents at 64 bits too. Minecraft's keys are 1024 (servers),
     * 2048 (chat) and 4096 bits (Mojang's).
     */
    static final int MAX_MODULUS_BITS = 4096;

    static final int MAX_EXPONENT_BITS = 64;

    /** Whether this reads X25519 keys (26.4's login key exchange) rather than RSA ones. */
    private final boolean xdh;

    private TKeyFactory(boolean xdh) {
        this.xdh = xdh;
    }

    public static TKeyFactory getInstance(String algorithm) throws NoSuchAlgorithmException {
        String name = algorithm.toUpperCase(Locale.ROOT);
        return switch (name) {
            case "RSA" -> new TKeyFactory(false);
            case "XDH", "X25519" -> new TKeyFactory(true);
            default -> throw new NoSuchAlgorithmException(algorithm + " KeyFactory not available");
        };
    }

    public final String getAlgorithm() {
        return xdh ? "XDH" : "RSA";
    }

    public final TPublicKey generatePublic(TKeySpec keySpec) throws TInvalidKeySpecException {
        if (!(keySpec instanceof TX509EncodedKeySpec x509)) {
            throw new TInvalidKeySpecException("Only X.509 public keys");
        }
        byte[] encoded = x509.getEncoded();
        if (xdh) {
            try {
                return XdhPublicKey.decode(encoded);
            } catch (RuntimeException e) {
                throw new TInvalidKeySpecException("Can't read the X25519 public key", e);
            }
        }
        try {
            SubjectPublicKeyInfo info = SubjectPublicKeyInfo.getInstance(encoded);
            if (!PKCSObjectIdentifiers.rsaEncryption.equals(info.getAlgorithm().getAlgorithm())) {
                throw new TInvalidKeySpecException("Not an RSA key");
            }
            RSAPublicKey numbers = RSAPublicKey.getInstance(info.parsePublicKey());
            if (numbers.getModulus().bitLength() > MAX_MODULUS_BITS
                    || numbers.getPublicExponent().bitLength() > MAX_EXPONENT_BITS) {
                throw new TInvalidKeySpecException("RSA key too big");
            }
            AsymmetricKeyParameter key = PublicKeyFactory.createKey(info);
            if (!(key instanceof RSAKeyParameters rsa) || rsa.isPrivate()) {
                throw new TInvalidKeySpecException("Not an RSA public key");
            }
            return new RsaPublicKey(rsa, encoded);
        } catch (IOException | RuntimeException e) {
            throw new TInvalidKeySpecException("Can't read the public key", e);
        }
    }

    public final TPrivateKey generatePrivate(TKeySpec keySpec) throws TInvalidKeySpecException {
        if (xdh) {
            throw new TInvalidKeySpecException("X25519 private keys are only generated, never read");
        }
        if (!(keySpec instanceof TPKCS8EncodedKeySpec pkcs8)) {
            throw new TInvalidKeySpecException("Only PKCS#8 private keys");
        }
        byte[] encoded = pkcs8.getEncoded();
        try {
            PrivateKeyInfo info = PrivateKeyInfo.getInstance(encoded);
            if (!PKCSObjectIdentifiers.rsaEncryption.equals(
                    info.getPrivateKeyAlgorithm().getAlgorithm())) {
                throw new TInvalidKeySpecException("Not an RSA key");
            }
            AsymmetricKeyParameter key = PrivateKeyFactory.createKey(info);
            if (!(key instanceof RSAKeyParameters rsa) || !rsa.isPrivate()) {
                throw new TInvalidKeySpecException("Not an RSA private key");
            }
            return new RsaPrivateKey(rsa, encoded);
        } catch (IOException | RuntimeException e) {
            throw new TInvalidKeySpecException("Can't read the private key", e);
        }
    }
}
