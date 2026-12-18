package meteorport.features.portals;

import incari.framework.setting.BooleanSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Portals: allows you to use GUIs normally while in a Nether Portal.
 *
 * <p>Vanilla closes the game's screens the moment you stand in a portal. Meteor keeps them open by
 * stopping the client's portal screen handling while a screen is up. The facade has no say in the
 * game's portal input handling yet (docs/meteor/PATCHES.md, P-45 portal screen handling), so the
 * module carries the setting and a query, and the adapter will apply it once the hook lands.
 */
public final class Portals extends MeteorModule {

    private final BooleanSetting keepScreens = settings()
            .bool("keep-screens", "Keep screens", true)
            .describedAs("Keeps screens open while you stand in a portal.");

    public Portals() {
        super("portals", "Portals", "Allows you to use GUIs normally while in a Nether Portal.", MeteorCategory.PLAYER);
    }

    /** Whether screens should stay open in a portal; the adapter reads this. */
    public boolean keepScreens() {
        return isEnabled() && keepScreens.get();
    }
}
