package meteorport.features.autobrewer;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;

/**
 * Auto Brewer: brews the chosen potion for you while a brewing stand screen is open.
 *
 * <p>Meteor drives the brewing stand's menu directly: it takes the bottles, inserts water
 * bottles, adds nether wart and the potion's ingredients, and collects the result, all through
 * container slot clicks. The port's facade moves slots only inside the player's own inventory,
 * so the stand's slots are out of reach; the module detects the brewing screen and reports the
 * gap instead of guessing at slot indexes it can't read.
 *
 * <p>What needs the hook: container screen slot reads and clicks (docs/meteor/PATCHES.md, P-27;
 * Meteor reaches the menu through {@code BrewingStandMenu} and {@code InvUtils}'s container
 * moves). Once it lands, the potion choice below drives the state machine Meteor runs.
 */
public final class AutoBrewer extends MeteorModule {

    private enum PotionChoice {
        /** Potion of Strength. */
        Strength("Strength"),
        /** Potion of Fire Resistance. */
        FireResistance("Fire Resistance"),
        /** Potion of Swiftness. */
        Swiftness("Swiftness"),
        /** Potion of Healing. */
        Healing("Healing"),
        /** Potion of Night Vision. */
        NightVision("Night Vision");

        private final String label;

        PotionChoice(String label) {
            this.label = label;
        }
    }

    private final ChoiceSetting<PotionChoice> potion =
            settings().choice("potion", "Potion", PotionChoice.values(), PotionChoice.Strength, choice -> choice.label);
    private final BooleanSetting autoClose = settings()
            .bool("auto-close", "Auto close", false)
            .describedAs("Closes the brewing stand once a round of steps would finish.");

    private boolean warned;

    public AutoBrewer() {
        super("autobrewer", "Auto Brewer", "Automatically brews the chosen potion.", MeteorCategory.WORLD);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        warned = false;
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null) {
            return;
        }
        boolean brewingOpen = self.openScreen().contains("brewing");
        if (brewingOpen && !warned) {
            warned = true;
            info("Container slot control isn't ported yet (docs/meteor/PATCHES.md, P-27); brew by hand for now. "
                    + "Profile: " + potion.get().label
                    + (autoClose.get() ? ", auto close on." : ", auto close off."));
        }
        if (!brewingOpen) {
            warned = false;
        }
    }
}
