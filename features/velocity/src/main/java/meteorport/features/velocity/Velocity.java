package meteorport.features.velocity;

import incari.framework.event.Events;
import incari.framework.event.Knockback;
import incari.framework.event.PacketEvent;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.FloatSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;
import meteorport.util.Utils;

/**
 * Velocity: controls how much knockback pushes you, Meteor's movement-combat staple.
 *
 * <p>Horizontal and vertical percentages scale every push the server gives the player; 0/0 is the
 * classic full cancel. Explosions and fishing rods are separate server pushes: Meteor scales the
 * explosion's motion per setting — the port routes explosion pushes through the knockback event
 * too once the adapter hook lands; until then explosions are cancelled only at 0/0, where scaling
 * and cancelling mean the same thing.
 *
 * <p>Known gap against Meteor 1:1: the fisherman toggle can't read the motion packet's target id
 * through the facade yet (docs/meteor/PATCHES.md, P-42), so while it's on every entity-motion
 * packet the client would apply is cancelled, not just your own.
 */
public final class Velocity extends MeteorModule {

    private final FloatSetting horizontal = settings()
            .decimal("horizontal", "Horizontal", 0, 100, 1, 0)
            .describedAs("How much sideways knockback stays, in percent.");
    private final FloatSetting vertical = settings()
            .decimal("vertical", "Vertical", 0, 100, 1, 0)
            .describedAs("How much upward knockback stays, in percent.");
    private final IntSetting chance = settings()
            .integer("chance", "Chance", 0, 100, 100)
            .describedAs("How often the change applies, in percent.");
    private final BooleanSetting explosions = settings()
            .bool("explosions", "Explosions", true)
            .describedAs("Also cancels the knockback explosions give.");
    private final BooleanSetting fisherman =
            settings().bool("fisherman", "Fisherman", false).describedAs("Also cancels the pull a fishing rod gives.");

    public Velocity() {
        super("velocity", "Velocity", "Controls how much knockback pushes you.", MeteorCategory.COMBAT);
        on(Events.KNOCKBACK, this::onKnockback);
        on(Events.PACKET_RECEIVE, this::onPacketReceive);
    }

    private void onKnockback(Knockback knockback) {
        if (chance.get() < 100 && Utils.RANDOM.nextInt(100) >= chance.get()) {
            return;
        }
        float horizontalFactor = horizontal.get() / 100.0f;
        float verticalFactor = vertical.get() / 100.0f;
        if (horizontalFactor == 0 && verticalFactor == 0) {
            knockback.cancel();
            return;
        }
        knockback.set(
                knockback.x() * horizontalFactor, knockback.y() * verticalFactor, knockback.z() * horizontalFactor);
    }

    private void onPacketReceive(PacketEvent packet) {
        String type = packet.typeName();
        boolean bothZero = horizontal.get() == 0 && vertical.get() == 0;
        if ("ClientboundExplodePacket".equals(type) && explosions.get() && bothZero) {
            packet.cancel();
        } else if ("ClientboundSetEntityMotionPacket".equals(type) && fisherman.get()) {
            packet.cancel();
        }
    }
}
