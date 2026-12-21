package meteorport;

import incari.framework.event.PacketEvent;
import incari.framework.game.Game;
import java.util.List;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import org.jspecify.annotations.Nullable;

/**
 * The game as the port's modules see it: Meteor's {@code mc} surface on the framework's {@link
 * Game}. The client's adapter implements it; the hooks behind each method are listed in
 * docs/meteor/PATCHES.md. Every read is a cheap snapshot the module may keep for the tick.
 */
public interface MeteorGame extends Game {

    /** The local player, or {@code null} before a world is joined. */
    @Nullable
    SelfView self();

    /** The world the player is in, or {@code null} before a world is joined. (Named worldView: the framework's Game already has world(), the server's address.) */
    @Nullable
    WorldView worldView();

    /** Every entity the client knows about, as a fresh snapshot this tick. */
    List<EntityView> entities();

    /** The entity with this network id, or {@code null}. */
    @Nullable
    EntityView entity(int id);

    /** Sends a packet the game already made, bypassing the send event (Blink re-orders). */
    void sendPacket(PacketEvent packet);

    /**
     * Sends a packet the game already made without the port's listeners seeing it again
     * (Meteor's {@code sendSilently}): Blink's pulse release flushes what it already holds.
     */
    void sendPacketSilently(PacketEvent packet);

    /**
     * Prints a line in the chat HUD, Meteor's feedback channel: {@code [source] message}, the
     * bracket part grey. Nothing goes to the server and no toast shows.
     */
    void chatLine(String source, String message);

    /** Sends a chat message or command, exactly as the player typed it. */
    void sendChat(String message);

    /**
     * Sets the game's field of view, 1 to 180 (the FOV command, Meteor's {@code fov}). Returns
     * whether the game accepted it (false before the options exist).
     */
    boolean setFov(int fov);

    /**
     * Changes the local player's gamemode client-side (the gamemode command, Meteor's
     * {@code gm}): survival, creative, adventure or spectator. Returns whether the name was one
     * of the four and the game's mode exists.
     */
    boolean setGamemode(String name);

    /** Leaves the server or world right now (Auto Log). */
    void disconnect(String reason);

    /** The current frame's partial tick, 0 to 1, for smoothing renders. */
    float tickDelta();
}
