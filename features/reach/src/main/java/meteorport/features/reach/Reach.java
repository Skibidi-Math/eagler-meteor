package meteorport.features.reach;

import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Reach: gives you super long arms.
 *
 * <p>Meteor adds to the game's block and entity interaction ranges, up to a block each. The
 * facade has no reach control yet (docs/meteor/PATCHES.md, P-40 interaction range), so the module
 * carries the two settings and the note the framework can already report: on vanilla servers you
 * may give yourself up to 4 blocks of additional reach for specific actions — interacting with
 * block entities (chests, furnaces, and so on) or with vehicles. This does not work on paper
 * servers.
 *
 * <p>{@link #blockReach} and {@link #entityReach} are the extra distances the adapter will apply
 * once the hook lands; the module keeps itself honest meanwhile by touching nothing.
 */
public final class Reach extends MeteorModule {

    private final FloatSetting blockReach = settings()
            .decimal("extra-block-reach", "Extra block reach", 0, 1, 0.1f, 0)
            .describedAs("The distance to add to your block reach.");
    private final FloatSetting entityReach = settings()
            .decimal("extra-entity-reach", "Extra entity reach", 0, 1, 0.1f, 0)
            .describedAs("The distance to add to your entity reach.");

    public Reach() {
        super("reach", "Reach", "Gives you super long arms.", MeteorCategory.PLAYER);
    }

    /** The extra block reach while on, or 0. */
    public double blockReach() {
        return isEnabled() ? blockReach.get() : 0;
    }

    /** The extra entity reach while on, or 0. */
    public double entityReach() {
        return isEnabled() ? entityReach.get() : 0;
    }
}
