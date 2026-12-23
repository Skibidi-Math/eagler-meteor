package meteorport.features.rpbypass;

import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Rp Bypass: auto accepts server resource packs, DupersUnited's RpBypass.
 *
 * <p>The mod answers the game's resource-pack prompt with acceptance (its
 * {@code ResourcePackBypass} mixin). The answer is the game's own screen flow, below the port's
 * events (PATCHES P-24 &mdash; the same hook the port's Server Spoof waits on, whose Spoof
 * resource pack setting does this module's work), so the module is an honest stub: the setting
 * ships, nothing runs, nothing throws, and P-24 honors both modules when it lands.
 */

public final class RpBypass extends MeteorModule {

    public RpBypass() {
        super("rpbypass", "Rp Bypass", "Auto accepts server resource packs.", MeteorCategory.MISC);
        // No listeners: the behavior sits below the port's events; its hook's doc says what
        // reads these settings when it lands.
    }
}
