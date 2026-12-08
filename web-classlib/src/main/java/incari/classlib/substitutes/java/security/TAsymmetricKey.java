package incari.classlib.substitutes.java.security;

import incari.classlib.substitutes.java.security.spec.TAlgorithmParameterSpec;
import org.jspecify.annotations.Nullable;

/**
 * {@code java.security.AsymmetricKey}, which TeaVM lacks: a public or private key, and the
 * parameters it's for (26.4's key exchange checks its peer's curve this way).
 */
public interface TAsymmetricKey extends TKey {

    /** The key's parameters, or null where it has none to name (RSA's here). */
    default @Nullable TAlgorithmParameterSpec getParams() {
        return null;
    }
}
