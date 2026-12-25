package meteorport.features.antihunger;

import incari.framework.event.Events;
import incari.framework.event.PacketEvent;
import incari.framework.setting.BooleanSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;

/**
 * AntiHunger: reduces (does not remove) hunger consumption.
 *
 * <p>Meteor spoofs the ground flag of the movement packets so sprint-jumping looks like flying to
 * the server's hunger logic. In 26.x the ground flag travels in its own packet, the move player
 * status packet, so the port drops that packet instead: while you stand on ground with no fall
 * distance and aren't mining, the "on ground" status is withheld. The tick you land, one status is
 * let through so the server still registers the landing (Meteor's ignore-packet window).
 *
 * <p>Known gap against Meteor 1:1: the sprint-spoof cancels the start-sprinting command packet,
 * but the port's packet event carries only the packet's type name, not its action field, and
 * cancelling every command packet would break sneaking too. The sprint setting stands by for the
 * packet-field hook (docs/meteor/PATCHES.md, P-42).
 */
public final class AntiHunger extends MeteorModule {

    private final BooleanSetting sprint = settings()
            .bool("sprint", "Sprint", true)
            .describedAs("Cancels start-sprint packets once packet fields are readable (P-42).");
    private final BooleanSetting onGround = settings()
            .bool("on-ground", "On ground", true)
            .describedAs("Withholds the ground status while it would cost hunger.");

    /** Whether the ground status was on last tick, to spot the landing tick. */
    private boolean lastOnGround;

    public AntiHunger() {
        super("antihunger", "Anti Hunger", "Reduces hunger consumption.", MeteorCategory.PLAYER);
        on(Events.PACKET_SEND, this::onPacketSend);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        MeteorGame game = meteor();
        lastOnGround = game != null && game.self() != null && game.self().onGround();
        if (sprint.get() && meteor() != null) {
            info("Sprint spoof needs packet fields (P-42) and is not applied yet.");
        }
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null) {
            return;
        }
        // A status let through on the landing tick keeps fall damage working.
        lastOnGround = self.onGround();
    }

    private void onPacketSend(PacketEvent packet) {
        if (!onGround.get()
                || !packet.typeName().contains("MovePlayer")
                || !packet.typeName().endsWith("StatusOnly")) {
            return;
        }
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.touchingWater() || self.touchingLava()) {
            return;
        }
        if (self.onGround() && self.fallDistance() <= 0 && lastOnGround) {
            packet.cancel();
        }
    }
}
