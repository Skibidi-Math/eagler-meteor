package incari.framework.event;

import org.jspecify.annotations.Nullable;

/**
 * A packet on its way to or from the server, as {@link Events#PACKET_SEND} and {@link
 * Events#PACKET_RECEIVE} hand it to listeners. One object per direction, reused every packet:
 * listeners read and cancel it during the call and keep no reference.
 *
 * <p>The packet itself is the game's own type, so it's carried as an opaque object: modules act on
 * its type name, and the adapter-side helpers in {@code :client} translate the details (docs/meteor/PATCHES.md).
 */
public final class PacketEvent {

    private String typeName = "";
    private @Nullable Object raw = null;
    private boolean cancelled;

    /** The game's side: fills the carrier for this packet. */
    public void reset(String typeName, @Nullable Object raw) {
        this.typeName = typeName;
        this.raw = raw;
        this.cancelled = false;
    }

    /** The packet's class name, e.g. {@code ServerboundMovePlayerPacket$Pos}. */
    public String typeName() {
        return typeName;
    }

    /** The game's packet object, or null for a module-constructed placeholder. Keep no reference. */
    public @Nullable Object raw() {
        return raw;
    }

    /** Whether a listener cancelled the packet: it isn't sent, or isn't applied. */
    public boolean isCancelled() {
        return cancelled;
    }

    /** Cancels the packet: the game drops it instead of sending or applying it. */
    public void cancel() {
        cancelled = true;
    }
}
