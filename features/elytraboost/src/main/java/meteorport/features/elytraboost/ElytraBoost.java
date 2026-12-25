package meteorport.features.elytraboost;

import incari.framework.event.ClickListener;
import incari.framework.event.Events;
import incari.framework.event.PacketEvent;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;

/**
 * ElytraBoost: boosts your elytra as if you used a firework, Meteor's way.
 *
 * <p>Right-clicking with a firework rocket while gliding gives you a rocket-strength push along
 * your look direction. With {@code anti-consume} on, the use packets for that click are cancelled
 * so the server never takes the rocket out of your hand.
 *
 * <p>Known gaps against Meteor 1:1: Meteor spawns a real firework rocket entity that carries you
 * the way vanilla does; the port can't spawn entities (PATCHES, P-18), so the push is a single
 * velocity impulse sized like a rocket's first tick. The rocket's duration setting has nothing to
 * apply it to and the launch sound isn't played (both need P-18). Gliding is inferred from an
 * elytra on the chest while airborne - the facade has no gliding flag (P-17).
 */
public final class ElytraBoost extends MeteorModule {

    private static final String FIREWORK_ROCKET = "minecraft:firework_rocket";
    private static final String ELYTRA = "minecraft:elytra";
    /** The one-tick impulse of a plain vanilla rocket, the port's stand-in for the entity. */
    private static final double ROCKET_IMPULSE = 1.85;

    private final BooleanSetting dontConsumeFirework = settings()
            .bool("anti-consume", "Anti consume", true)
            .describedAs("Cancels the use packets of the boosting click, so the rocket stays in your hand.");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final IntSetting fireworkLevel = settings()
            .integer("firework-duration", "Firework duration", 0, 255, 0)
            .describedAs("The rocket's flight duration (needs the entity spawn hook, P-18).");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting playSound = settings()
            .bool("play-sound", "Play sound", true)
            .describedAs("Plays the launch sound (needs the entity spawn hook, P-18).");

    private boolean suppressUsePackets;

    public ElytraBoost() {
        super("elytra-boost", "Elytra Boost", "Boosts your elytra as if you used a firework.", MeteorCategory.MOVEMENT);
        // onTick clears the boost window's packet suppression: without this the flag latches
        // true after the first boost click and cancels every use packet until re-toggled.
        tickEveryTick();
        on(Events.CLICK, this::onClick);
        on(Events.PACKET_SEND, this::onPacketSend);
    }

    @Override
    protected void onEnable() {
        suppressUsePackets = false;
    }

    @Override
    protected void onTick() {
        suppressUsePackets = false;
    }

    private void onClick(int button) {
        if (button != ClickListener.RIGHT) {
            return;
        }
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead() || !self.openScreen().isEmpty()) {
            return;
        }
        if (!FIREWORK_ROCKET.equals(self.heldItemId())
                || !ELYTRA.equals(self.slot(37).itemId())
                || self.onGround()) {
            return;
        }

        double yaw = Math.toRadians(self.yaw());
        double pitch = Math.toRadians(self.pitch());
        double dx = -Math.sin(yaw) * Math.cos(pitch);
        double dy = -Math.sin(pitch);
        double dz = Math.cos(yaw) * Math.cos(pitch);
        self.addVel(dx * ROCKET_IMPULSE, dy * ROCKET_IMPULSE, dz * ROCKET_IMPULSE);
        suppressUsePackets = dontConsumeFirework.get();
    }

    private void onPacketSend(PacketEvent event) {
        if (!suppressUsePackets) {
            return;
        }
        String type = event.typeName();
        if (type.equals("ServerboundUseItemPacket") || type.equals("ServerboundUseItemOnPacket")) {
            event.cancel();
        }
    }
}
