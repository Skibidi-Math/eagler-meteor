package meteorport.features.autosmelter;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;

/**
 * Auto Smelter: refuels furnaces, feeds them smeltables and collects the results.
 *
 * <p>Meteor drives the furnace's menu while its screen is open: it checks the fuel slot,
 * moves fuel and smeltable items in, takes the results out, and can close the screen when
 * done. The port's facade moves slots only inside the player's own inventory, so the furnace's
 * three menu slots are out of reach; the module detects the furnace screen and reports the gap
 * instead of guessing at slot indexes it can't read.
 *
 * <p>What needs the hook: container screen slot reads and clicks (docs/meteor/PATCHES.md, P-27;
 * Meteor reads {@code AbstractFurnaceMenu}'s slots directly). Once it lands, the fuel and
 * smeltable choices below drive the same loop Meteor runs.
 */
public final class AutoSmelter extends MeteorModule {

    private enum FuelChoice {
        /** Coal, the default. */
        Coal("Coal"),
        /** Charcoal. */
        Charcoal("Charcoal"),
        /** Dried kelp blocks, the cheap bulk fuel. */
        DriedKelpBlock("Dried kelp block"),
        /** Lava buckets, the long haul. */
        LavaBucket("Lava bucket");

        private final String label;

        FuelChoice(String label) {
            this.label = label;
        }
    }

    private final ChoiceSetting<FuelChoice> fuel = settings().choice(
            "fuel-item", "Fuel", FuelChoice.values(), FuelChoice.Coal, choice -> choice.label);
    private final BooleanSetting disableWhenOutOfItems =
            settings().bool("disable-when-out-of-items", "Disable when out of items", true);
    private final BooleanSetting autoClose = settings().bool("auto-close", "Auto close", false);

    private boolean warned;

    public AutoSmelter() {
        super("autosmelter", "Auto Smelter", "Automatically smelts items from your inventory.", MeteorCategory.WORLD);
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
        String screen = self.openScreen();
        boolean furnaceOpen = screen.contains("furnace") || screen.contains("blast") || screen.contains("smoker");
        if (furnaceOpen && !warned) {
            warned = true;
            info("Container slot control isn't ported yet (docs/meteor/PATCHES.md, P-27); smelt by hand for now. "
                    + "Profile: " + fuel.get().label
                    + (disableWhenOutOfItems.get() ? ", disable when out of items on." : "")
                    + (autoClose.get() ? ", auto close on." : ""));
        }
        if (!furnaceOpen) {
            warned = false;
        }
    }
}
