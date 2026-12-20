package meteorport.features.norotate;

import incari.framework.event.Events;
import incari.framework.event.PacketEvent;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * NoRotate: attempts to block rotations sent from server to client.
 *
 * <p>Servers (and anticheats) sometimes send a packet that snaps your look. In 26.x that packet is
 * the clientbound player-rotation packet; while the module is on, the port cancels it before the
 * game applies it, so your view and the movement packets keep the rotation you chose. Position
 * teleport packets are left alone, as Meteor leaves them: cancelling those would desync the
 * client.
 */
public final class NoRotate extends MeteorModule {

    public NoRotate() {
        super(
                "norotate",
                "No Rotate",
                "Attempts to block rotations sent from server to client.",
                MeteorCategory.PLAYER);
        on(Events.PACKET_RECEIVE, this::onPacketReceive);
    }

    private void onPacketReceive(PacketEvent packet) {
        // 26.x splits look into its own packet; older bundles carried it in the position packet.
        if (packet.typeName().contains("PlayerRotation")) {
            packet.cancel();
        }
    }
}
