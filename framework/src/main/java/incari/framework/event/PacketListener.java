package incari.framework.event;

/** Receives {@link Events#PACKET_SEND} and {@link Events#PACKET_RECEIVE}. */
@FunctionalInterface
public interface PacketListener {

    /** A packet the game is about to send, or that just arrived. */
    void onPacket(PacketEvent event);
}
