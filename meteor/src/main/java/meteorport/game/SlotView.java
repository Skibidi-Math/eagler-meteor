package meteorport.game;

/**
 * One inventory slot's contents, as {@link SelfView#slot} returns it. A snapshot; modules keep no
 * reference past the tick.
 */
public interface SlotView {

    boolean empty();

    /** The item's id, e.g. {@code minecraft:totem_of_undying}, or {@code ""}. */
    String itemId();

    int count();

    /** The item's total durability, 0 for unbreakable items. */
    int maxDurability();

    /** The durability already spent. */
    int damage();

    /** The durability left. */
    default int durabilityLeft() {
        return maxDurability() - damage();
    }

    /** Enchantment ids with levels, comma separated, {@code ""} when none. */
    String enchantments();

    /** Whether the item restores hunger when eaten. */
    boolean isFood();

    /** Whether the item is one of the four armor pieces. */
    boolean isArmor();

    /** Whether the item is a totem of undying. */
    boolean isTotem();
}
