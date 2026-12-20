package incari.classlib.substitutes.javax.crypto;

import incari.classlib.security.XdhPrivateKey;
import incari.classlib.security.XdhPublicKey;
import incari.classlib.substitutes.java.security.TInvalidAlgorithmParameterException;
import incari.classlib.substitutes.java.security.TInvalidKeyException;
import incari.classlib.substitutes.java.security.TKey;
import incari.classlib.substitutes.java.security.spec.TAlgorithmParameterSpec;
import incari.classlib.substitutes.java.security.spec.TNamedParameterSpec;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Locale;
import org.bouncycastle.crypto.agreement.X25519Agreement;
import org.jspecify.annotations.Nullable;

/**
 * {@code javax.crypto.KeyAgreement}, which TeaVM lacks, for X25519 only: the shared secret of
 * 26.4's login key exchange, with Bouncy Castle (ADR 0070). As the JDK's, it refuses a peer key
 * that makes an all-zero secret.
 */
public class TKeyAgreement {

    private @Nullable XdhPrivateKey own;
    private byte @Nullable [] secret;

    private TKeyAgreement() {}

    public static TKeyAgreement getInstance(String algorithm) throws NoSuchAlgorithmException {
        String name = algorithm.toUpperCase(Locale.ROOT);
        if (!name.equals("XDH") && !name.equals("X25519")) {
            throw new NoSuchAlgorithmException(algorithm + " KeyAgreement not available");
        }
        return new TKeyAgreement();
    }

    public final String getAlgorithm() {
        return "XDH";
    }

    public final void init(TKey key) throws TInvalidKeyException {
        if (!(key instanceof XdhPrivateKey xdh)) {
            throw new TInvalidKeyException("Not an X25519 private key");
        }
        own = xdh;
        secret = null;
    }

    public final void init(TKey key, SecureRandom random) throws TInvalidKeyException {
        init(key);
    }

    public final void init(TKey key, @Nullable TAlgorithmParameterSpec params)
            throws TInvalidKeyException, TInvalidAlgorithmParameterException {
        if (params != null && !TNamedParameterSpec.isX25519(params)) {
            throw new TInvalidAlgorithmParameterException("Only X25519");
        }
        init(key);
    }

    public final void init(TKey key, @Nullable TAlgorithmParameterSpec params, SecureRandom random)
            throws TInvalidKeyException, TInvalidAlgorithmParameterException {
        init(key, params);
    }

    /** X25519 has one phase: the peer's public key, which must be the last. Returns no key. */
    public final @Nullable TKey doPhase(TKey key, boolean lastPhase) throws TInvalidKeyException {
        XdhPrivateKey current = own;
        if (current == null) {
            throw new IllegalStateException("Not initialized");
        }
        if (!lastPhase) {
            throw new IllegalStateException("X25519 has only one phase");
        }
        if (!(key instanceof XdhPublicKey peer)) {
            throw new TInvalidKeyException("Not an X25519 public key");
        }
        X25519Agreement agreement = new X25519Agreement();
        agreement.init(current.parameters());
        byte[] result = new byte[agreement.getAgreementSize()];
        try {
            agreement.calculateAgreement(peer.parameters(), result, 0);
        } catch (IllegalStateException e) {
            // Bouncy Castle's word for a small-order peer key: an all-zero secret.
            throw new TInvalidKeyException("The peer's key makes no secret");
        }
        secret = result;
        return null;
    }

    public final byte[] generateSecret() {
        byte[] result = secret;
        if (result == null) {
            throw new IllegalStateException("No phase done");
        }
        // As the JDK, the agreement resets: the next secret needs another phase.
        secret = null;
        return result;
    }
}
