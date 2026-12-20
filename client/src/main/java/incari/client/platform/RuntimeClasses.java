package incari.client.platform;

/**
 * Whether the platform can make classes at run time. Since 26.4 the game generates a class per
 * worldgen delegate ({@code util.monomorphizer}, through {@code java.lang.classfile} and hidden
 * classes) so the JIT can inline through it. The browser build has neither, and no JIT to help:
 * its entry point switches this off, and the delegates are used as they are.
 */
public final class RuntimeClasses {

    private static volatile boolean available = true;

    private RuntimeClasses() {}

    /** Switches class generation off; call before the game starts. */
    public static void disable() {
        available = false;
    }

    /** Hook ({@code MonomorphizableDelegate}): whether to generate monomorphic delegate classes. */
    public static boolean available() {
        return available;
    }
}
