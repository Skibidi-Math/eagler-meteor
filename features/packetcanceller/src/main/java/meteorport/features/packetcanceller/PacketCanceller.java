package meteorport.features.packetcanceller;

import incari.framework.event.Events;
import incari.framework.event.PacketEvent;
import incari.framework.setting.StringSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;
import meteorport.util.TypeList;

/**
 * Packet Canceller: drops the packets you name, in either direction.
 *
 * <p>Meteor keeps two packet-type sets and cancels matching packets before they're sent or
 * applied — a packet is cancelled when its registry type is in the set, exactly. The port's
 * packets are identified by their class name ({@code PacketEvent.typeName()}), so the two list
 * settings are comma-separated names and a packet is cancelled when its type name
 * <em>contains</em> one of them (the {@link meteorport.util.TypeList} fragment match): a
 * fragment names a whole family ({@code ServerboundMovePlayerPacket} covers {@code Pos},
 * {@code Rot}, {@code PosRot} and {@code StatusOnly} at once), while the full name
 * ({@code ServerboundMovePlayerPacket$Pos}) narrows to that one kind, Meteor's exact type.
 */
public final class PacketCanceller extends MeteorModule {

    private final StringSetting s2c = settings()
            .add(new StringSetting("s2c-packets", "S2C packets", ""))
            .describedAs("Comma-separated received-packet type names to cancel, e.g. ClientboundEntityEventPacket.");
    private final StringSetting c2s = settings()
            .add(new StringSetting("c2s-packets", "C2S packets", ""))
            .describedAs("Comma-separated sent-packet type names to cancel, e.g. ServerboundMovePlayerPacket$Pos.");

    public PacketCanceller() {
        super("packetcanceller", "Packet Canceller", "Cancels certain packets.", MeteorCategory.PACKET);
        on(Events.PACKET_RECEIVE, this::onReceive);
        on(Events.PACKET_SEND, this::onSend);
    }

    private void onReceive(PacketEvent packet) {
        if (TypeList.has(s2c.get(), packet.typeName())) {
            packet.cancel();
        }
    }

    private void onSend(PacketEvent packet) {
        if (TypeList.has(c2s.get(), packet.typeName())) {
            packet.cancel();
        }
    }
}
