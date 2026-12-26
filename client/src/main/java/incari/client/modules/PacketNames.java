package incari.client.modules;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** A packet's name as modules match it: its class's name without the package. */
final class PacketNames {

    private static final Map<Class<?>, String> NAMES = new ConcurrentHashMap<>();

    private PacketNames() {}

    static String of(Class<?> type) {
        return NAMES.computeIfAbsent(
                type, key -> key.getName().substring(key.getName().lastIndexOf('.') + 1));
    }
}
