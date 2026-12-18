package meteorport.features.bossstack;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Boss Stack: stacks the boss bars to keep the HUD clear, Meteor's BossStack.
 *
 * <p>The settings mirror Meteor's: bars with the same name stack into one with an x-count, the
 * names can hide altogether, and the space between bars tightens.
 *
 * <p>Known gaps against Meteor 1:1: everything but the settings. Meteor intercepts the game's
 * boss-bar rendering in three places — the iterator that picks which bars draw, the text above
 * each bar, and the spacing between them — and counts duplicates into a per-bar map. The facade
 * fires no boss-bar event: no bars, no names, no spacing, nothing to read or restyle. The
 * settings are kept so the profile stays close to Meteor's and the module is ready when the hook
 * lands. Hooks: the boss-bar render events (iterator, text, spacing) the Meteor mixins provide
 * (see the README).
 */
public final class BossStack extends MeteorModule {

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting stack =
            settings().bool("stack", "Stack", true).describedAs("Stacks boss bars and adds a counter to the text.");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting hideName = settings().bool("hide-name", "Hide name", false);

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final FloatSetting spacing = settings()
            .decimal("bar-spacing", "Bar spacing", 0, 50, 1, 10)
            .describedAs("The spacing between each boss bar.");

    public BossStack() {
        super("boss-stack", "Boss Stack", "Stacks boss bars to keep your HUD clear.", MeteorCategory.RENDER);
    }
}
