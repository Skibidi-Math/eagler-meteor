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
 * <p>The port's hook sits where Meteor's {@code ConnectionMixin} does, at the head of the
 * connection's {@code exceptionCaught}: a thrown decode error returns before the game's own
 * handler disconnects (patches/meteor, the exception-catch hook; {@code TimeoutException} and
 * {@code SkipPacketEncoderException} still kill the connection, as in Meteor). Still a gap:
 * the compression-limit and bundle-size side of Meteor's mixins — an oversized packet that
 * doesn't throw is not caught here yet (docs/meteor/PATCHES.md, P-46).
 */
public final class AntiPacketKick extends MeteorModule {

    private final BooleanSetting catchExceptions = settings()
            .bool("catch-exceptions", "Catch exceptions", false)
            .describedAs("Drops corrupted packets instead of disconnecting.");
    private final BooleanSetting logExceptions = settings()
            .bool("log-exceptions", "Log exceptions", true)
            .describedAs("Reports every dropped packet's error to the client log.")
            .visibleWhen(catchExceptions::get);

    public AntiPacketKick() {
        super(
                "antipacketkick",
                "Anti Packet Kick",
                "Prevents disconnection from large packets.",
                MeteorCategory.PACKET);
        // No listeners: the failing packets die before any event fires. The exception-catch hook
        // wires the adapter straight to these settings.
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
