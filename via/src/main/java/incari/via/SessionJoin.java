package incari.via;

import org.jspecify.annotations.Nullable;

/**
 * Tells Mojang's session server that the player is joining a server, as an online-mode server
 * requires before it lets the player in. The client supplies it: Via has no account to sign in with.
 */
@FunctionalInterface
public interface SessionJoin {

    /**
     * Joins the server whose hash is {@code serverHash}. Blocks on the session server: Via calls it
     * on the executor it was given with this, never on the network thread.
     *
     * @return null when joined, else why not, in the player's words
     */
    @Nullable
    String join(String serverHash);
}
