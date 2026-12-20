package meteorport.features.packetlogger;

import incari.framework.event.Events;
import incari.framework.event.PacketEvent;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.StringSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;

/**
 * Packet Logger: logs the packets you name, in either direction.
 *
 * <p>Meteor logs matching packets to chat or a file with timestamps, per-type counts and a
 * summary on disable. The port matches by class-name fragment (comma-separated names checked
 * against {@code PacketEvent.typeName()}) and reports through the chat HUD by default with an
 * optional HH:mm:ss.SSS timestamp; per-type counts are kept in a small table and the summary is
 * printed when the module turns off.
 *
 * <p>Known gaps against Meteor 1:1: file logging (the browser's file storage belongs to the
 * framework's config layer, not modules) and packet data dumps ({@code PacketEvent}'s body is
 * opaque; a payload printer would be adapter-side). Type lists are edited in the settings
 * screen (StringSetting renders there).
 */
public final class PacketLogger extends MeteorModule {

    private static final int MAX_TYPES = 64;

    private final StringSetting s2c = settings()
            .add(new StringSetting("s2c-packets", "S2C packets", ""))
            .describedAs("Comma-separated received-packet type names to log (empty = nothing).");
    private final StringSetting c2s = settings()
            .add(new StringSetting("c2s-packets", "C2S packets", ""))
            .describedAs("Comma-separated sent-packet type names to log.");
    private final BooleanSetting showTimestamp = settings().bool("show-timestamp", "Show timestamp", true);
    private final BooleanSetting logToChat = settings()
            .bool("log-to-chat", "Log to chat", true)
            .describedAs("Prints every matched packet as a chat line, Meteor's channel.");
    private final BooleanSetting showCount = settings().bool("show-count", "Show count", true);
    private final BooleanSetting showSummary = settings()
            .bool("show-summary", "Show summary", true)
            .describedAs("Prints the per-type counts when the module turns off.");

    private final String[] types = new String[MAX_TYPES];
    private final int[] counts = new int[MAX_TYPES];
    private int typeCount;

    public PacketLogger() {
        super("packetlogger", "Packet Logger", "Logs certain packets.", MeteorCategory.MISC);
        on(Events.PACKET_RECEIVE, this::onReceive);
        on(Events.PACKET_SEND, this::onSend);
    }

    private void onReceive(PacketEvent packet) {
        if (matches(s2c.get(), packet.typeName())) {
            log(packet.typeName(), "S2C");
        }
    }

    private void onSend(PacketEvent packet) {
        if (matches(c2s.get(), packet.typeName())) {
            log(packet.typeName(), "C2S");
        }
    }

    private void log(String typeName, String direction) {
        int index = indexOf(typeName);
        if (index < 0 && typeCount < MAX_TYPES) {
            index = typeCount++;
            types[index] = typeName;
            counts[index] = 0;
        }
        if (index >= 0) {
            counts[index]++;
        }
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        StringBuilder message = new StringBuilder(direction).append(' ').append(typeName);
        if (showCount.get() && index >= 0) {
            message.append(" x").append(counts[index]);
        }
        if (showTimestamp.get()) {
            // Meteor stamps HH:mm:ss.SSS; java.time's formatter needs reflection the browser's
            // closed world can't see, so the digits are built by hand.
            java.time.LocalTime now = java.time.LocalTime.now(java.time.ZoneId.systemDefault());
            message.append(" (")
                    .append(now.getHour() < 10 ? "0" : "")
                    .append(now.getHour())
                    .append(":")
                    .append(now.getMinute() < 10 ? "0" : "")
                    .append(now.getMinute())
                    .append(":")
                    .append(now.getSecond() < 10 ? "0" : "")
                    .append(now.getSecond())
                    .append(".")
                    .append(String.format(java.util.Locale.ROOT, "%03d", now.getNano() / 1_000_000))
                    .append(")");
        }
        if (logToChat.get()) {
            game.chatLine(name(), message.toString());
        } else {
            game.showMessage(name(), message.toString());
        }
    }

    private int indexOf(String typeName) {
        for (int i = 0; i < typeCount; i++) {
            if (types[i].equals(typeName)) {
                return i;
            }
        }
        return -1;
    }

    /** Whether the type name contains any comma-separated fragment of the list. */
    static boolean matches(String list, String typeName) {
        if (list.isEmpty() || typeName.isEmpty()) {
            return false;
        }
        int start = 0;
        while (start <= list.length()) {
            int comma = list.indexOf(',', start);
            String fragment = comma < 0 ? list.substring(start) : list.substring(start, comma);
            fragment = fragment.trim();
            if (!fragment.isEmpty() && typeName.contains(fragment)) {
                return true;
            }
            if (comma < 0) {
                break;
            }
            start = comma + 1;
        }
        return false;
    }

    @Override
    protected void onDisable() {
        MeteorGame game = meteor();
        if (game == null || !showSummary.get() || typeCount == 0) {
            typeCount = 0;
            return;
        }
        StringBuilder summary = new StringBuilder();
        for (int i = 0; i < typeCount; i++) {
            summary.append(types[i]).append(": ").append(counts[i]);
            if (i < typeCount - 1) {
                summary.append(", ");
            }
        }
        if (logToChat.get()) {
            game.chatLine(name(), summary.toString());
        } else {
            game.showMessage(name(), summary.toString());
        }
        typeCount = 0;
    }
}
