package meteorport.features.packetlogger;

import incari.framework.event.Events;
import incari.framework.event.PacketEvent;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.StringSetting;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.util.TypeList;

/**
 * Packet Logger: logs the packets you name, in either direction.
 *
 * <p>Meteor logs matching packets with a timestamp, the direction and the per-type count, and
 * prints a count summary sorted by count when it turns off. The port matches by type-name
 * fragment ({@code PacketEvent.typeName()} contains an entry, the canceller's matching) and
 * prints the same lines in the chat HUD: {@code [HH:mm:ss.SSS] <- S2C TypeName (#3)} received and
 * {@code [HH:mm:ss.SSS] -> C2S TypeName (#1)} sent, with {@code show-packet-data} appending the
 * packet's own toString (the packet is opaque to the port, but Java can still print it).
 *
 * <p>Known gaps against Meteor 1:1: file logging (the browser's file storage belongs to the
 * framework's config layer, not modules). With chat off the port logs nothing, as Meteor does
 * with both channels off.
 */
public final class PacketLogger extends MeteorModule {

    private final StringSetting s2c = settings()
            .add(new StringSetting("s2c-packets", "S2C packets", ""))
            .describedAs("Comma-separated received-packet type names to log, e.g. ClientboundEntityEventPacket.");
    private final StringSetting c2s = settings()
            .add(new StringSetting("c2s-packets", "C2S packets", ""))
            .describedAs("Comma-separated sent-packet type names to log.");
    private final BooleanSetting showTimestamp = settings().bool("show-timestamp", "Show timestamp", true);
    private final BooleanSetting logToChat = settings()
            .bool("log-to-chat", "Log to chat", true)
            .describedAs("Prints every matched packet as a chat line, Meteor's channel.");
    private final BooleanSetting showCount = settings().bool("show-count", "Show count", true);
    private final BooleanSetting showPacketData = settings()
            .bool("show-packet-data", "Show packet data", false)
            .describedAs("Appends the packet's own text after the type name.");
    private final BooleanSetting showSummary = settings()
            .bool("show-summary", "Show summary", true)
            .describedAs("Prints the per-type counts when the module turns off.");

    /** Insertion-ordered counts, Meteor's per-type table. */
    private final Map<String, Integer> counts = new LinkedHashMap<>();

    public PacketLogger() {
        super("packetlogger", "Packet Logger", "Logs certain packets.", MeteorCategory.PACKET);
        on(Events.PACKET_RECEIVE, this::onReceive);
        on(Events.PACKET_SEND, this::onSend);
    }

    private void onReceive(PacketEvent packet) {
        if (TypeList.has(s2c.get(), packet.typeName())) {
            log(packet, "<- S2C");
        }
    }

    private void onSend(PacketEvent packet) {
        if (TypeList.has(c2s.get(), packet.typeName())) {
            log(packet, "-> C2S");
        }
    }

    private void log(PacketEvent packet, String direction) {
        String typeName = packet.typeName();
        MeteorGame game = meteor();
        if (game == null || !logToChat.get()) {
            return; // no channel is on: Meteor returns before counting, so nothing accrues
        }
        counts.merge(typeName, 1, Integer::sum);
        StringBuilder message = new StringBuilder();
        if (showTimestamp.get()) {
            message.append('[').append(timestamp()).append("] ");
        }
        message.append(direction).append(' ').append(typeName);
        if (showCount.get()) {
            message.append(" (#").append(counts.get(typeName)).append(')');
        }
        if (showPacketData.get()) {
            message.append("\n  Data: ").append(packet.raw());
        }
        game.chatLine(name(), message.toString());
    }

    /** The HH:mm:ss.SSS stamp, built by hand: the browser's closed world has no date formatter. */
    private static String timestamp() {
        java.time.LocalTime now = java.time.LocalTime.now(java.time.ZoneId.systemDefault());
        return two(now.getHour())
                + ":"
                + two(now.getMinute())
                + ":"
                + two(now.getSecond())
                + "."
                + String.format(java.util.Locale.ROOT, "%03d", now.getNano() / 1_000_000);
    }

    private static String two(int value) {
        return value < 10 ? "0" + value : String.valueOf(value);
    }

    @Override
    protected void onDisable() {
        MeteorGame game = meteor();
        if (game == null || !showSummary.get() || counts.isEmpty()) {
            counts.clear();
            return;
        }
        // Meteor's summary: a header, the total, then one line per type, most counted first.
        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(counts.entrySet());
        sorted.sort((a, b) -> b.getValue() - a.getValue());
        int total = 0;
        for (Map.Entry<String, Integer> entry : sorted) {
            total += entry.getValue();
        }
        game.chatLine(name(), "--- SUMMARY ---");
        game.chatLine(name(), "Final packet counts (total " + total + "):");
        for (Map.Entry<String, Integer> entry : sorted) {
            game.chatLine(name(), "  " + entry.getKey() + ": " + entry.getValue());
        }
        counts.clear();
    }
}
