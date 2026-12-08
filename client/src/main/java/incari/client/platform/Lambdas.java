package incari.client.platform;

import org.jspecify.annotations.Nullable;

/**
 * Lambda identity where the platform doesn't share non-capturing lambdas. The JVM hands out one
 * object per non-capturing lambda site, and some game code recognises a lambda by {@code ==}. TeaVM
 * makes a new object each time the site runs, but gives each site a class of its own, so the class
 * tells the same lambda apart from any other.
 */
public final class Lambdas {

    private Lambdas() {}

    /**
     * Hook ({@code CommandBox.convertNodePermissionCheck}): whether {@code lambda} comes from the
     * same non-capturing lambda site as {@code known}. Brigadier's default requirement ({@code s ->
     * true}) is the one the game asks about; without this the browser can't build the command tree,
     * so no world opens.
     */
    public static boolean sameSite(@Nullable Object lambda, @Nullable Object known) {
        if (lambda == known) {
            return true;
        }
        return lambda != null && known != null && lambda.getClass() == known.getClass();
    }
}
