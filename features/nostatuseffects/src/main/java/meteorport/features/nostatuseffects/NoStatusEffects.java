package meteorport.features.nostatuseffects;

import incari.framework.setting.BooleanSetting;
import java.util.Locale;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * NoStatusEffects: blocks specified status effects.
 *
 * <p>Meteor keeps the listed effects from touching the player client-side, so levitation, jump
 * boost, slow falling and dolphin's grace never move you against your will. The facade can't
 * suppress a status effect yet (docs/meteor/PATCHES.md, P-43 status effect access), so the module
 * ships the effect switches — the same four defaults as Meteor — and the decision, and the
 * adapter will apply it once the hook lands.
 */
public final class NoStatusEffects extends MeteorModule {

    private final BooleanSetting levitation = settings().bool("levitation", "Levitation", true);
    private final BooleanSetting jumpBoost = settings().bool("jump-boost", "Jump boost", true);
    private final BooleanSetting slowFalling = settings().bool("slow-falling", "Slow falling", true);
    private final BooleanSetting dolphinsGrace = settings().bool("dolphins-grace", "Dolphin's grace", true);

    public NoStatusEffects() {
        super("nostatuseffects", "No Status Effects", "Blocks specified status effects.", MeteorCategory.PLAYER);
    }

    /** Whether the named effect should be blocked, matched on the effect view's display name. */
    public boolean shouldBlock(String effectName) {
        if (!isEnabled() || effectName == null) {
            return false;
        }
        String lower = effectName.toLowerCase(Locale.ROOT);
        if (lower.contains("levitation")) {
            return levitation.get();
        }
        if (lower.contains("jump boost")) {
            return jumpBoost.get();
        }
        if (lower.contains("slow falling")) {
            return slowFalling.get();
        }
        if (lower.contains("dolphin")) {
            return dolphinsGrace.get();
        }
        return false;
    }
}
