package meteorport.util;

/**
 * A comma-separated list of packet type names, matched exactly. The port's packets are
 * identified by their class name ({@code PacketEvent.typeName()}, e.g.
 * {@code ServerboundMovePlayerPacket$Pos}), and Meteor's packet modules match a packet's
 * registry type against a set — exact equality. A listed entry must be the packet's full type
 * name, because a bare {@code Pos} wouldn't say which move kind it cancels.
 */
public final class TypeList {

    private TypeList() {}

    /** Whether {@code typeName} equals any comma-separated entry of {@code list}. */
    public static boolean has(String list, String typeName) {
        return at(list, typeName) >= 0;
    }

    /** The offset of {@code typeName} in the comma-separated {@code list}, or -1. */
    public static int at(String list, String typeName) {
        if (list == null || list.isEmpty() || typeName == null || typeName.isEmpty()) {
            return -1;
        }
        int start = 0;
        int length = list.length();
        while (start <= length) {
            int comma = list.indexOf(',', start);
            String entry = comma < 0 ? list.substring(start) : list.substring(start, comma);
            entry = entry.trim();
            if (entry.equals(typeName)) {
                return start;
            }
            if (comma < 0) {
                break;
            }
            start = comma + 1;
        }
        return -1;
    }
}
