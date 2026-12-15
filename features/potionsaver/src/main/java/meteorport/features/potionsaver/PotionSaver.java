package meteorport.features.potionsaver;

import incari.framework.setting.BooleanSetting;
import java.util.Locale;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;

/**
 * PotionSaver: stops potion effects ticking when you stand still.
 *
 * <p>Meteor freezes the durations of the good effects it lists (strength, absorption, resistance
 * and friends) while you aren't moving, so a potion drunk before a fight doesn't tick away while
 * you wait. The freeze itself writes into the client's effect instances, which the facade can't
 * reach yet (docs/meteor/PATCHES.md, P-43 status effect access), so the module carries the
 * setting, the default effect set and the should-freeze decision for the adapter.
 *
 * <p>The stationary check is live: the module watches the player's own motion each tick, so the
 * query only says yes while you actually stand still.
 */
public final class PotionSaver extends MeteorModule {

    /** The effects the module freezes by default, matched on their display names. */
    private static final String[] DEFAULT_EFFECTS = {
        "strength",
        "absorption",
        "resistance",
        "fire resistance",
        "speed",
        "haste",
        "regeneration",
        "water breathing",
        "saturation",
        "luck",
        "slow falling",
        "dolphin",
        "conduit power",
        "hero of the village"
    };

    private final BooleanSetting onlyWhenStationary = settings()
            .bool("only-when-stationary", "Only when stationary", false)
            .describedAs("Only freezes effects when you aren't moving.");

    private boolean stationary = true;

    public PotionSaver() {
        super(
                "potionsaver",
                "Potion Saver",
                "Stops potion effects ticking when you stand still.",
                MeteorCategory.PLAYER);
        tickEveryTick();
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        var self = game.self();
        if (self == null) {
            stationary = false;
            return;
        }
        stationary = self.velX() == 0 && self.velZ() == 0;
    }

    /** Whether the named effect's clock should hold still right now. */
    public boolean shouldFreeze(String effectName) {
        if (!isEnabled() || effectName == null) {
            return false;
        }
        if (onlyWhenStationary.get() && !stationary) {
            return false;
        }
        String lower = effectName.toLowerCase(Locale.ROOT);
        for (String name : DEFAULT_EFFECTS) {
            if (lower.contains(name)) {
                return true;
            }
        }
        return false;
    }
}
