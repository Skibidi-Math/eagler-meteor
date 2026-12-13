package meteorport.features.fastuse;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.IntSetting;
import incari.framework.setting.StringSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * FastUse: allows you to use items at very high speeds.
 *
 * <p>Meteor shortens the game's item-use cooldown (the four ticks between placements) to the
 * setting's value, for every item or for the chosen ones, with blocks behind their own switch.
 * The port exposes the same settings and computes the same cooldown value, but nothing applies it
 * yet: the game's use cooldown isn't writable from the facade (docs/meteor/PATCHES.md, P-41
 * mining and item-use control), so the module is a guarded no-op until that hook lands.
 *
 * <p>{@link #cooldownFor} carries the decision the adapter will call once the hook exists, so the
 * behaviour is already specified and testable.
 */
public final class FastUse extends MeteorModule {

    /** Splits the item list; {@code ,} is no regex. */
    private static final java.util.regex.Pattern LIST_SPLIT = java.util.regex.Pattern.compile(",");

    private enum Mode {
        All,
        Some
    }

    private final ChoiceSetting<Mode> mode = settings()
            .choice("mode", "Mode", Mode.values(), Mode.All, value -> switch (value) {
                case All -> "All";
                case Some -> "Some";
            });
    private final StringSetting items = settings()
            .add(new StringSetting("items", "Items", ""))
            .describedAs("Item ids to fast use in Some mode, separated by commas (text lists render later).");
    private final BooleanSetting blocks =
            settings().bool("blocks", "Blocks", false).describedAs("Fast-places blocks in Some mode.");
    private final IntSetting cooldown = settings().integer("cooldown", "Cooldown (ticks)", 0, 4, 0);

    public FastUse() {
        super("fastuse", "Fast Use", "Allows you to use items at very high speeds.", MeteorCategory.PLAYER);
    }

    @Override
    protected void onEnable() {
        if (blocks.get() && meteor() != null) {
            info("Block fast-place needs the mining and item-use control hook (P-41).");
        }
    }

    /** The use cooldown the game should apply for the held item; the vanilla default is 4. */
    public int cooldownFor(String heldItemId) {
        if (mode.get() == Mode.All || matchesSome(heldItemId)) {
            return cooldown.get();
        }
        return 4;
    }

    @SuppressWarnings("StringSplitter")
    private boolean matchesSome(String heldItemId) {
        if (heldItemId.isEmpty()) {
            return false;
        }
        for (String id : LIST_SPLIT.split(items.get())) {
            if (!id.isBlank() && heldItemId.equals(id.trim())) {
                return true;
            }
        }
        return false;
    }
}
