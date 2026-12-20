package meteorport.util;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The friends list, Meteor's friends system: entities whose names are here are skipped by every
 * combat module's targeting. Editable through the {@code .friends} command. Persistence into the
 * profile's config is noted in docs/meteor/PORT-STATUS.md as pending.
 */
public final class FriendSystem {

    private static final Set<String> FRIENDS = new HashSet<>();

    private FriendSystem() {}

    /** Whether the name is a friend, ignoring case. Empty names never are. */
    public static boolean isFriend(String name) {
        if (name == null || name.isEmpty()) {
            return false;
        }
        return FRIENDS.contains(name.toLowerCase(java.util.Locale.ROOT));
    }

    /** Adds a friend; returns false when they already were one. */
    public static boolean add(String name) {
        return FRIENDS.add(name.toLowerCase(java.util.Locale.ROOT));
    }

    /** Removes a friend; returns false when they weren't one. */
    public static boolean remove(String name) {
        return FRIENDS.remove(name.toLowerCase(java.util.Locale.ROOT));
    }

    /** Every friend, in the case they were added with. */
    public static List<String> all() {
        return new ArrayList<>(FRIENDS);
    }

    /** Removes every friend. */
    public static void clear() {
        FRIENDS.clear();
    }
}
