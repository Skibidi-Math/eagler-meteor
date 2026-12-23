package meteorport.features.hideplayers;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Hide Players: hides other players, DupersUnited's HidePlayers.
 *
 * <p>The mod stops the other players' models from drawing, all of them or the ones inside its
 * Distance (3 to 100). The entity render pipeline is below the port's events (PATCHES P-38, the
 * hook ESP's shader and glow modes wait on too), so the module is an honest stub: the settings
 * ship, nothing runs, nothing throws. The hook reads the settings the day it lands.
 */
public final class HidePlayers extends MeteorModule {

    private final BooleanSetting hideAll = settings()
            .bool("hide-all", "HideAll", true)
            .describedAs("Hides every other player; needs the render hook (P-38).");
    private final FloatSetting distance = settings()
            .decimal("distance", "Distance", 3, 100, 0.5f, 5)
            .describedAs("Hides players within this many blocks; needs P-38.");

    public HidePlayers() {
        super("hideplayers", "Hide Players", "Hides other players.", MeteorCategory.RENDER);
        // No listeners: the behavior sits below the port's events; P-38's adapter reads these
        // settings directly.
    }

    /** Whether the hook should hide every player, or only those inside the distance. */
    public boolean hideAll() {
        return hideAll.get();
    }

    /** The distance the hook hides players within. */
    public float distance() {
        return distance.get();
    }
}
