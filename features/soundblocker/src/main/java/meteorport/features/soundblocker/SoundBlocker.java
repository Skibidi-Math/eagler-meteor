package meteorport.features.soundblocker;

import incari.framework.setting.StringSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Sound Blocker: cancels out selected sounds.
 *
 * <p>Meteor fires a {@code PlaySoundEvent} from its {@code SoundSystemMixin} right before the
 * sound engine starts a sound instance, and cancels the ones whose id is on its list. The port
 * has no sound hook yet: nothing in the facade sees a sound being played, so there's nothing to
 * cancel (docs/meteor/PATCHES.md, P-23).
 *
 * <p>The setting ships as a comma-separated list of sound ids ({@code minecraft:entity.
 * creeper.primed}) matching Meteor's, edited through the profile config until text settings
 * render. The module is wired for the day the hook lands: {@code shouldBlock(String)} is the
 * predicate the adapter will call.
 */
public final class SoundBlocker extends MeteorModule {

    private final StringSetting sounds = settings().add(new StringSetting(
            "sounds", "Sounds", ""))
            .describedAs("Comma-separated sound ids to block, e.g. minecraft:entity.creeper.primed.");

    public SoundBlocker() {
        super("soundblocker", "Sound Blocker", "Cancels out selected sounds.", MeteorCategory.MISC);
        // No listeners: no sound hook exists yet (P-23). The adapter will call shouldBlock.
    }

    /**
     * Whether the sound with this id is blocked right now, the predicate Meteor's mixin calls;
     * matching is exact on the full id.
     */
    public boolean shouldBlock(String soundId) {
        if (!isEnabled() || soundId.isEmpty()) {
            return false;
        }
        String list = sounds.get();
        if (list.isEmpty()) {
            return false;
        }
        int start = 0;
        while (start <= list.length()) {
            int comma = list.indexOf(',', start);
            String candidate = comma < 0 ? list.substring(start) : list.substring(start, comma);
            candidate = candidate.trim();
            if (candidate.equals(soundId)) {
                return true;
            }
            if (comma < 0) {
                break;
            }
            start = comma + 1;
        }
        return false;
    }
}
