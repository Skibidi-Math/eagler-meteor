package incari.classlib.security;

import incari.classlib.substitutes.java.security.TPublicKey;
import incari.classlib.substitutes.java.security.spec.TAlgorithmParameterSpec;
import incari.classlib.substitutes.java.security.spec.TNamedParameterSpec;
import java.io.IOException;
import java.util.Arrays;
import org.bouncycastle.asn1.ASN1ObjectIdentifier;
import org.bouncycastle.asn1.x509.AlgorithmIdentifier;
import org.bouncycastle.asn1.x509.SubjectPublicKeyInfo;
import org.bouncycastle.crypto.params.X25519PublicKeyParameters;

/**
 * An X25519 public key for the browser build's {@code KeyFactory}, {@code KeyPairGenerator} and
 * {@code KeyAgreement}: 26.4's login key exchange (ADR 0070). Its encoding is X.509, as the game
 * sends it and hashes it.
 */
public final class XdhPublicKey implements TPublicKey {

    private static final long serialVersionUID = 1L;

    /** id-X25519 (RFC 8410), the algorithm of an X25519 key's X.509 and PKCS#8 encodings. */
    static final ASN1ObjectIdentifier X25519 = new ASN1ObjectIdentifier("1.3.101.110");

    private final transient X25519PublicKeyParameters parameters;
    private final byte[] encoded;

    public XdhPublicKey(X25519PublicKeyParameters parameters) {
        this.parameters = parameters;
        try {
            this.encoded = new SubjectPublicKeyInfo(
                            new AlgorithmIdentifier(XdhPublicKey.X25519), parameters.getEncoded())
                    .getEncoded();
        } catch (IOException e) {
            throw new IllegalStateException("Can't encode an X25519 key", e);
        }
    }

    /** Reads an X.509 encoding, or throws if it isn't an X25519 public key. */
    public static XdhPublicKey decode(byte[] encoded) {
        SubjectPublicKeyInfo info = SubjectPublicKeyInfo.getInstance(encoded);
        if (!XdhPublicKey.X25519.equals(info.getAlgorithm().getAlgorithm())) {
            throw new IllegalArgumentException("Not an X25519 key");
        }
        byte[] raw = info.getPublicKeyData().getOctets();
        if (raw.length != X25519PublicKeyParameters.KEY_SIZE) {
            throw new IllegalArgumentException("An X25519 key of " + raw.length + " bytes");
        }
        return new XdhPublicKey(new X25519PublicKeyParameters(raw, 0));
    }

    public X25519PublicKeyParameters parameters() {
        return parameters;
    }

    @Override
    public String getAlgorithm() {
        return "XDH";
    }

    @Override
    public String getFormat() {
        return "X.509";
    }

    @Override
    public byte[] getEncoded() {
        return encoded.clone();
    }

    @Override
    public TAlgorithmParameterSpec getParams() {
        return TNamedParameterSpec.X25519;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof XdhPublicKey that && Arrays.equals(encoded, that.encoded);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(encoded);
    }

    @Override
    public String toString() {
        return "X25519 public key";
    }
}
