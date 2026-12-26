package meteorport.util;

/**
 * A comma-separated list of packet type names, matched by fragment. The port's packets are
 * identified by their class name without the package ({@code PacketEvent.typeName()}, e.g.
 * {@code ServerboundMovePlayerPacket$Pos}), and an entry matches when the type name
 * <em>contains</em> it. A fragment names a whole family: {@code ServerboundMovePlayerPacket}
 * covers its {@code Pos}, {@code Rot}, {@code PosRot} and {@code StatusOnly} kinds at once; the full name
 * ({@code ServerboundMovePlayerPacket$Pos}) still narrows to one kind, the way Meteor's exact
 * registry-type set does with its per-kind ids.
 */
public final class TypeList {

    private TypeList() {}

    /** Whether {@code typeName} contains any comma-separated entry of {@code list}. */
    public static boolean has(String list, String typeName) {
        return at(list, typeName) >= 0;
    }

    /** The offset of the first matching entry in the comma-separated {@code list}, or -1. */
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
            // An empty entry (a stray comma) matches nothing: contains("") would match all.
            if (!entry.isEmpty() && typeName.contains(entry)) {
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
