package meteorport.features.nominingtrace;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.StringSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * NoMiningTrace: allows you to mine blocks through entities.
 *
 * <p>Meteor filters the crosshair's block trace so mobs standing in front of a wall don't eat the
 * click: while a pickaxe (or any hand, per the setting) is up, the trace skips the blacklisted
 * entities. The port can't change the game's crosshair trace yet (docs/meteor/PATCHES.md, P-41
 * mining control), so the module carries the setting and the decision, and the adapter will apply
 * it once the hook lands.
 *
 * <p>{@link #canWork} is that decision: whether the trace should skip entities for the held hand
 * and the entity type in front of the camera.
 */
public final class NoMiningTrace extends MeteorModule {

    /** Splits the entity list; {@code ,} is no regex. */
    private static final java.util.regex.Pattern LIST_SPLIT = java.util.regex.Pattern.compile(",");

    private final BooleanSetting onlyWhenHoldingPickaxe = settings().bool(
            "only-when-holding-a-pickaxe", "Only when holding a pickaxe", true);
    private final StringSetting blacklistedEntities = settings().add(new StringSetting(
            "blacklisted-entities", "Blacklisted entities", ""))
            .describedAs("Entity type ids to interact with normally, separated by commas.");

    public NoMiningTrace() {
        super("nominingtrace", "No Mining Trace", "Allows you to mine blocks through entities.", MeteorCategory.PLAYER);
    }

    /**
     * Whether the trace may skip entities right now: the module is on, the hand rule passes
     * (checked by the adapter, which sees the held items), and the entity in the way isn't
     * blacklisted.
     */
    @SuppressWarnings("StringSplitter")
    public boolean canWork(boolean holdingPickaxe, String entityTypeId) {
        if (!isEnabled()) {
            return false;
        }
        if (onlyWhenHoldingPickaxe.get() && !holdingPickaxe) {
            return false;
        }
        for (String id : LIST_SPLIT.split(blacklistedEntities.get())) {
            if (!id.isBlank() && entityTypeId.equals(id.trim())) {
                return false;
            }
        }
        return true;
    }
}
