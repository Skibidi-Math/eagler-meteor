package meteorport.features.packetcanceller;

import incari.framework.event.Events;
import incari.framework.event.PacketEvent;
import incari.framework.setting.StringSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Packet Canceller: drops the packets you name, in either direction.
 *
 * <p>Meteor keeps two packet-type sets and cancels matching packets before they're sent or
 * applied. The port's packets are identified by their class name ({@code PacketEvent.typeName()},
 * e.g. {@code ServerboundMovePlayerPacket$Pos}), so the two list settings are comma-separated
 * name fragments; a packet whose type name contains a listed fragment is cancelled. Matching by
 * fragment keeps {@code $Pos} and {@code $PosRot} coverable with one entry, which Meteor's
 * per-type set can't do; listing full class names gives exact behavior.
 *
 * <p>Settings screen note: text settings don't render in the settings screen yet, so the lists
 * are edited through the profile config until the visitor grows a text row.
 */
public final class PacketCanceller extends MeteorModule {

    private final StringSetting s2c = settings()
            .add(new StringSetting("s2c-packets", "S2C packets", ""))
            .describedAs("Comma-separated received-packet type names to cancel, e.g. ClientboundEntityEventPacket.");
    private final StringSetting c2s = settings()
            .add(new StringSetting("c2s-packets", "C2S packets", ""))
            .describedAs("Comma-separated sent-packet type names to cancel, e.g. ServerboundMovePlayerPacket$Pos.");

    public PacketCanceller() {
        super("packetcanceller", "Packet Canceller", "Cancels certain packets.", MeteorCategory.MISC);
        on(Events.PACKET_RECEIVE, this::onReceive);
        on(Events.PACKET_SEND, this::onSend);
    }

    private void onReceive(PacketEvent packet) {
        if (matches(s2c.get(), packet.typeName())) {
            packet.cancel();
        }
    }

    private void onSend(PacketEvent packet) {
        if (matches(c2s.get(), packet.typeName())) {
            packet.cancel();
        }
    }

    /** Whether the type name contains any comma-separated fragment of the list. */
    static boolean matches(String list, String typeName) {
        if (list.isEmpty() || typeName.isEmpty()) {
            return false;
        }
        int start = 0;
        int length = list.length();
        while (start <= length) {
            int comma = list.indexOf(',', start);
            String fragment = comma < 0 ? list.substring(start) : list.substring(start, comma);
            fragment = fragment.trim();
            if (!fragment.isEmpty() && typeName.contains(fragment)) {
                return true;
            }
            if (comma < 0) {
                break;
            }
            start = comma + 1;
        }
        return false;
    }
}
