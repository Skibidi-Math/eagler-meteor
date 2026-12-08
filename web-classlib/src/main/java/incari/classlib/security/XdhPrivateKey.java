package incari.classlib.security;

import incari.classlib.substitutes.java.security.TPrivateKey;
import incari.classlib.substitutes.java.security.spec.TAlgorithmParameterSpec;
import incari.classlib.substitutes.java.security.spec.TNamedParameterSpec;
import java.io.IOException;
import org.bouncycastle.asn1.DEROctetString;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.asn1.x509.AlgorithmIdentifier;
import org.bouncycastle.crypto.params.X25519PrivateKeyParameters;

/**
 * An X25519 private key from the browser build's {@code KeyPairGenerator} (ADR 0070). It never
 * leaves the page: the login key exchange makes one per connection.
 */
public final class XdhPrivateKey implements TPrivateKey {

    private static final long serialVersionUID = 1L;

    private final transient X25519PrivateKeyParameters parameters;

    public XdhPrivateKey(X25519PrivateKeyParameters parameters) {
        this.parameters = parameters;
    }

    public X25519PrivateKeyParameters parameters() {
        return parameters;
    }

    @Override
    public String getAlgorithm() {
        return "XDH";
    }

    @Override
    public String getFormat() {
        return "PKCS#8";
    }

    @Override
    public byte[] getEncoded() {
        try {
            return new PrivateKeyInfo(
                            new AlgorithmIdentifier(XdhPublicKey.X25519), new DEROctetString(parameters.getEncoded()))
                    .getEncoded();
        } catch (IOException e) {
            throw new IllegalStateException("Can't encode an X25519 key", e);
        }
    }

    @Override
    public TAlgorithmParameterSpec getParams() {
        return TNamedParameterSpec.X25519;
    }

    @Override
    public String toString() {
        return "X25519 private key";
    }
}
