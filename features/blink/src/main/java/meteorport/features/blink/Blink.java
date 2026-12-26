package meteorport.features.blink;

import incari.framework.event.Events;
import incari.framework.event.PacketEvent;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import java.util.ArrayList;
import java.util.List;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;

/**
 * Blink: lets you teleport while suspending your motion updates, Meteor's way.
 *
 * <p>While the module is on, every outgoing player-move packet is cancelled and remembered; the
 * server sees you stand still, while you keep moving locally. When it turns off (or a pulse delay
 * elapses), the held packets go out in order and you snap to where you actually walked.
 *
 * <p>Known gaps against Meteor 1:1, and they are the reason this module is partial: the
 * hold-and-release half depends on the adapter re-sending the raw packet objects it handed the
 * module (PATCHES, P-12, the adapter-side packet buffer). The port cancels and queues reliably;
 * the release calls {@code sendPacket} on each queued event, which works once the adapter accepts
 * held packets, and costs nothing where it doesn't. Meteor's fake-player model at the start
 * position needs a client-side entity spawn (P-18), the cancel keybind can't be read from the
 * settings screen yet, and teleporting back on cancel needs a position setter the facade lacks.
 * Duplicate consecutive packets aren't collapsed - the port can't read inside a raw packet.
 */
public final class Blink extends MeteorModule {

    private static final int MAX_HELD = 400;

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting renderOriginal = settings()
            .bool("render-original", "Render original", true)
            .describedAs("Renders your player model at the original position (needs the fake-player hook, P-18).");

    private final IntSetting delay = settings()
            .integer("pulse-delay", "Pulse delay (ticks)", 0, 60, 0)
            .describedAs("After this many ticks, send all packets and start blinking again. 0 to disable.");

    private final List<HeldPacket> held = new ArrayList<>();
    private int timer;

    private record HeldPacket(String typeName, Object raw) {}

    public Blink() {
        super("blink", "Blink", "Allows you to teleport while suspending motion updates.", MeteorCategory.PACKET);
        tickEveryTick();
        on(Events.PACKET_SEND, this::onPacketSend);
        on(Events.LEAVE, this::onLeave);
    }

    @Override
    protected void onEnable() {
        held.clear();
        timer = 0;
    }

    @Override
    protected void onDisable() {
        int heldCount = held.size();
        float heldSeconds = timer / 20.0f;
        release();
        timer = 0;
        if (heldCount > 0) {
            info(String.format("Released %d held move packets after %.1fs.", heldCount, heldSeconds));
        }
    }

    private void onPacketSend(PacketEvent event) {
        if (!event.typeName().startsWith("ServerboundMovePlayerPacket")) {
            return;
        }
        // Past the cap the packet passes through, as Delay Packets' hold does: cancelling here
        // would drop it outright - the release would replay a truncated trail and the server's
        // idea of where the player is would never catch up.
        if (held.size() >= MAX_HELD) {
            return;
        }
        event.cancel();
        held.add(new HeldPacket(event.typeName(), event.raw()));
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        timer++;
        if (delay.get() > 0 && timer >= delay.get()) {
            release();
            timer = 0;
        }
    }

    private void onLeave() {
        held.clear();
        timer = 0;
    }

    /** Sends the held packets in order, silently (they were already heard once), then drops them. */
    private void release() {
        MeteorGame game = meteor();
        if (game == null || held.isEmpty()) {
            held.clear();
            return;
        }
        for (HeldPacket packet : held) {
            PacketEvent resend = new PacketEvent();
            resend.reset(packet.typeName(), packet.raw());
            // Meteor sends its flush with sendSilently: the release must not re-fire the send
            // event, or this module's own listener would cancel what it just released.
            game.sendPacketSilently(resend);
        }
        held.clear();
        timer = 0;
    }

    /** How long this blink has been held, in seconds, for the module list. */
    public String infoString() {
        return String.format("%.1f", timer / 20.0f);
    }
}
