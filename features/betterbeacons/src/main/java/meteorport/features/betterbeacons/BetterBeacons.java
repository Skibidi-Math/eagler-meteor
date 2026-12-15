package meteorport.features.betterbeacons;

import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Better Beacons: selects beacon effects unaffected by the beacon's level.
 *
 * <p>Meteor is a pure mixin: it edits the beacon screen's payment-item logic so every effect
 * (including the level-locked ones like Regeneration II) becomes pickable from a level one
 * beacon, and it remembers the last payment item you put in so a re-pick survives closing the
 * screen. The port's modules can't touch the beacon screen: container screens have no slot or
 * button access in the facade, so there is nothing to intercept today.
 *
 * <p>The module is an honest stub so the port's module list matches Meteor's 1:1: no settings
 * (Meteor's module ships none here), no listeners, nothing to throw. When the container-screen
 * hook (docs/meteor/PATCHES.md, P-27) grows the beacon menu's slots and buttons, the payment
 * rewrite lands adapter-side; nothing in this class changes.
 */
public final class BetterBeacons extends MeteorModule {

    public BetterBeacons() {
        super("betterbeacons", "Better Beacons", "Selects effects unaffected by beacon level.", MeteorCategory.MISC);
        // Nothing to subscribe to: the beacon screen is out of reach until P-27 grows the menu
        // access. This stub exists so the port's module list matches Meteor's 1:1, and toggling
        // it is free: no listeners run, no state exists, and nothing can fail.
    }
}
