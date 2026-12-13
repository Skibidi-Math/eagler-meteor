package meteorport.features.bettertab;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ColorSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Better Tab: various improvements to the tab list, Meteor's BetterTab.
 *
 * <p>The settings here mirror Meteor's: how many players the tab list shows in total and per
 * column, your own name highlighted in its color, friends highlighted in theirs, the ping shown
 * as a number, and the gamemode in a tag after the name.
 *
 * <p>Known gaps against Meteor 1:1: everything but the settings. Meteor rewrites each tab-list
 * entry's display name through its tab-overlay mixin, asks the friend system per entry, and
 * raises the list's caps; the facade has no tab-list hook at all — no entries, no ping, no
 * gamemode per player, and no way to restyle what the game draws. The settings are kept so the
 * profile stays close to Meteor's and the module is ready when the hook lands. Hooks: a tab-list
 * entry event (display name, latency, gamemode) and the list size caps (see the README).
 */
public final class BetterTab extends MeteorModule {

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final IntSetting tabSize = settings()
            .integer("tablist-size", "Tablist size", 1, 1000, 100)
            .describedAs("How many players in total to display in the tablist.");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final IntSetting tabHeight = settings()
            .integer("column-height", "Column height", 1, 1000, 20)
            .describedAs("How many players to display in each column.");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting self = settings().bool("highlight-self", "Highlight self", true);

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final ColorSetting selfColor = settings().add(new ColorSetting("self-color", "Self color", 0xFA821E, true));

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting friends = settings().bool("highlight-friends", "Highlight friends", true);

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting accurateLatency = settings()
            .bool("accurate-latency", "Accurate latency", true)
            .describedAs("Shows latency as a number in the tablist.");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting gamemode =
            settings().bool("gamemode", "Gamemode", false).describedAs("Displays the gamemode next to the nick.");

    public BetterTab() {
        super("better-tab", "Better Tab", "Various improvements to the tab list.", MeteorCategory.RENDER);
    }
}
