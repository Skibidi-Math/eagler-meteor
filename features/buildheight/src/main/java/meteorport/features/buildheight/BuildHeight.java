package meteorport.features.buildheight;

import incari.framework.event.Events;
import incari.framework.event.PacketEvent;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;

/**
 * Build Height: lets you interact with blocks at the build limit.
 *
 * <p>At the world's top the game can't trace a hit against the {@code up} face of the ceiling
 * block, so vanilla rewrites such clicks to miss. Meteor catches the outgoing
 * {@code ServerboundUseItemOnPacket} and flips its hit direction to {@code down} when the hit
 * sits at or above the build height, which reaches the block's underside instead.
 *
 * <p>The port sees packets as names only: {@code PacketEvent} carries the packet's class name
 * and an opaque body, and there's no way to read the hit position or rewrite the direction.
 * The module listens for the right packet to stay wired and applies nothing until the
 * physics-hooks family lands (docs/meteor/PATCHES.md, P-42's packet-field arm; Meteor's
 * {@code BlockHitResultAccessor} rewrite of the packet's hit result). One setting-less
 * listener, zero cost otherwise — Meteor's module has no settings either.
 */
public final class BuildHeight extends MeteorModule {

    /** The packet the module would rewrite once the hook lands. */
    private static final String USE_ITEM_ON = "ServerboundUseItemOnPacket";

    public BuildHeight() {
        super("buildheight", "Build Height", "Interacts with objects at the build limit.", MeteorCategory.WORLD);
        on(Events.PACKET_SEND, this::onPacketSend);
    }

    private void onPacketSend(PacketEvent packet) {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        // The rewrite itself needs the packet's fields (P-42); for now this only confirms the
        // packet type passes through this listener when someone extends the carrier.
        if (!packet.typeName().contains(USE_ITEM_ON)) {
            return;
        }
        // Nothing to read: the hit position and direction are opaque at this layer.
    }
}
