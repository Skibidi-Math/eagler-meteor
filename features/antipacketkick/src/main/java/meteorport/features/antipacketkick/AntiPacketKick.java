package meteorport.features.antipacketkick;

import incari.framework.setting.BooleanSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Anti Packet Kick: attempts to prevent you from being disconnected by large packets.
 *
 * <p>Meteor wraps the connection's decode step: when a packet fails to decode (a decompression
 * bomb, an oversized payload, a malformed chunk) the exception is caught and the packet dropped
 * instead of the connection dying. It can also log the caught exceptions.
 *
 * <p>The port's {@code PacketEvent} carries the packet after it decoded fine; the failing ones
 * never reach an event, and an oversized packet's size isn't visible on the events either. Both
 * need the decode-error and packet-size hooks (docs/meteor/PATCHES.md, P-46; Meteor's
 * {@code ConnectionMixin} catching the exceptions its {@code PacketDecoder} and decompressor
 * throw). The accessors below are what that hook reads; the module subscribes to nothing
 * meanwhile.
 */
public final class AntiPacketKick extends MeteorModule {

    private final BooleanSetting catchExceptions = settings()
            .bool("catch-exceptions", "Catch exceptions", false)
            .describedAs("Drops corrupted packets instead of disconnecting; needs the decode hook (P-46).");
    private final BooleanSetting logExceptions = settings()
            .bool("log-exceptions", "Log exceptions", true)
            .describedAs("Reports every dropped packet's type to the client log.")
            .visibleWhen(catchExceptions::get);

    public AntiPacketKick() {
        super("antipacketkick", "Anti Packet Kick", "Prevents disconnection from large packets.", MeteorCategory.MISC);
        // No listeners: the failing packets die before any event fires. P-46 wires the adapter
        // straight to these settings.
    }

    /** Whether the decode hook should swallow errors once it exists. */
    public boolean catchingExceptions() {
        return isEnabled() && catchExceptions.get();
    }

    /** Whether the decode hook should log what it drops once it exists. */
    public boolean loggingExceptions() {
        return isEnabled() && logExceptions.get();
    }
}
