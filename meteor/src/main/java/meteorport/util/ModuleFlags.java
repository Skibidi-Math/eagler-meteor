package meteorport.util;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Cross-module state the facade can't otherwise carry (feature modules may not depend on each
 * other, so shared flags live here). Modules set and read plain booleans by name.
 */
public final class ModuleFlags {

    /** AutoGap is mid-eat; AutoEat yields to it, as Meteor's {@code AutoGap.isEating()} does. */
    public static final AtomicBoolean AUTO_GAP_EATING = new AtomicBoolean(false);

    private ModuleFlags() {
    }
}
