package incari.classlib.substitutes.java.security.spec;

/**
 * {@code java.security.spec.NamedParameterSpec}, which TeaVM lacks: parameters known by name. Only
 * X25519 is supported by the browser build's key classes (26.4's login key exchange).
 */
public class TNamedParameterSpec implements TAlgorithmParameterSpec {

    public static final TNamedParameterSpec X25519 = new TNamedParameterSpec("X25519");
    public static final TNamedParameterSpec X448 = new TNamedParameterSpec("X448");
    public static final TNamedParameterSpec ED25519 = new TNamedParameterSpec("Ed25519");
    public static final TNamedParameterSpec ED448 = new TNamedParameterSpec("Ed448");

    private final String name;

    public TNamedParameterSpec(String stdName) {
        if (stdName == null) {
            throw new NullPointerException("stdName");
        }
        this.name = stdName;
    }

    public String getName() {
        return name;
    }

    /** Whether {@code params} names X25519, the one curve the browser build has. */
    public static boolean isX25519(TAlgorithmParameterSpec params) {
        return params instanceof TNamedParameterSpec named && named.name.equalsIgnoreCase("X25519");
    }
}
