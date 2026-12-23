package meteorport.features.anysign;

import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Any Sign: allows you to enter any text into a sign, DupersUnited's AnySign.
 *
 * <p>The mod lifts the sign editor's limits (its mixin drops the length and character checks the
 * game's sign screen applies, so any text goes on). The sign editor is a screen the port has no
 * hook into (PATCHES P-21, the hook Meteor's AutoSign waits on too), so the module is an honest
 * stub: the setting ships, nothing runs, nothing throws. The hook reads it the day it lands.
 */

public final class AnySign extends MeteorModule {

    public AnySign() {
        super("anysign", "Any Sign", "Allows you to enter any text into a sign", MeteorCategory.PACKET);
        // No listeners: the behavior sits below the port's events; its hook's doc says what
        // reads these settings when it lands.
    }
}
