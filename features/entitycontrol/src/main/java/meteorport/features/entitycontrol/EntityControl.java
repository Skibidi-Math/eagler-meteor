package meteorport.features.entitycontrol;

import incari.framework.event.Events;
import incari.framework.event.PacketEvent;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * EntityControl: lets you control rideable entities without a saddle, go faster and fly, Meteor's
 * way.
 *
 * <p>This is the most hook-bound module in the movement family: everything that makes it work
 * lives in the vehicle packets and the vehicle's move event, which the facade doesn't reach yet.
 * The port ships the settings with Meteor's names and values, and implements the one half that
 * the packet events already reach - cancelling the server's incoming vehicle move packets, the
 * {@code cancel-server-packets} option, which keeps the server's rubberbanding off your client
 * while you drive (with the same desync risk Meteor documents).
 *
 * <p>Everything else - saddle spoof, max jump, yaw lock, vehicle speed and vehicle flight - needs
 * the vehicle hooks (PATCHES, P-15: the entity move event plus reading and writing {@code
 * ServerboundMoveVehiclePacket}). Until then those settings do nothing; the module turns on
 * cleanly and costs nothing.
 */
public final class EntityControl extends MeteorModule {

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting spoofSaddle = settings()
            .bool("spoof-saddle", "Spoof saddle", false)
            .describedAs("Lets you control unsaddled entities (needs the vehicle hook, P-15).");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting maxJump = settings()
            .bool("max-jump", "Max jump", true)
            .describedAs("Sets the vehicle's jump power to maximum (needs the vehicle hook, P-15).");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting lockYaw = settings()
            .bool("lock-yaw", "Lock yaw", true)
            .describedAs("Locks the entity's yaw to yours (needs the vehicle hook, P-15).");

    private final BooleanSetting cancelServerPackets = settings()
            .bool("cancel-server-packets", "Cancel server packets", false)
            .describedAs("Cancels incoming vehicle move packets. Desyncs you if you make an invalid movement.");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting speed = settings()
            .bool("speed", "Speed", false)
            .describedAs("Makes vehicles go faster horizontally (needs the vehicle hook, P-15).");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final FloatSetting horizontalSpeed = settings()
            .decimal("horizontal-speed", "Horizontal speed", 0, 50, 0.5f, 10)
            .describedAs("Horizontal speed in blocks per second (needs the vehicle hook, P-15).");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting flight = settings()
            .bool("fly", "Fly", false)
            .describedAs("Lets you fly with entities (needs the vehicle hook, P-15).");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final FloatSetting verticalSpeed = settings()
            .decimal("vertical-speed", "Vertical speed", 0, 20, 0.5f, 6)
            .describedAs("Vertical speed in blocks per second (needs the vehicle hook, P-15).");

    public EntityControl() {
        super(
                "entity-control",
                "Entity Control",
                "Lets you control rideable entities without a saddle.",
                MeteorCategory.MOVEMENT);
        on(Events.PACKET_RECEIVE, this::onPacketReceive);
    }

    private void onPacketReceive(PacketEvent event) {
        if (cancelServerPackets.get() && event.typeName().equals("ClientboundMoveVehiclePacket")) {
            event.cancel();
        }
    }
}
