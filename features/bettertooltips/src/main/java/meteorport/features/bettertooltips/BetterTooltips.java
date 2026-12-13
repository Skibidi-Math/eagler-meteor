package meteorport.features.bettertooltips;

import incari.framework.event.ContainerTooltip;
import incari.framework.event.Events;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;

/**
 * Better Tooltips: more useful tooltips for certain items, Meteor's BetterTooltips, here for the
 * container previews the facade can serve.
 *
 * <p>The port flips the game's container tooltip into its grid preview when the pointer hovers
 * an item that holds others (a shulker box, a bundle): the contents draw as items instead of the
 * lines of text, optionally in the box's dye color, the way Meteor's container preview does.
 *
 * <p>Known gaps against Meteor 1:1: nearly everything else. Meteor previews maps, books, banners,
 * entities in buckets and bundles with its own tooltip renderers, adds food and status lines and
 * the item's byte size, shows hidden flags, and opens the container's contents on middle click.
 * The facade fires one tooltip event, for items holding others, with no item id, no tooltip
 * lines to append and no middle-click hook, so only the grid preview works, and Meteor's
 * "display when keybind held" can't be honored because a bind's pressed state isn't readable.
 * Hooks: item tooltip events (lines and renderers) and a key-pressed read (see the README).
 */
public final class BetterTooltips extends MeteorModule {

    /** When the preview shows, Meteor's DisplayWhen, minus the key the port can't read. */
    public enum When {
        /** Whenever the pointer hovers the item. */
        Always,
        /** Never; the game's text tooltip stays. */
        Never
    }

    private final ChoiceSetting<When> when = settings()
            .choice("display-when", "Display when", When.values(), When.Always, mode -> switch (mode) {
                case Always -> "Always";
                case Never -> "Never";
            });
    private final BooleanSetting tinted =
            settings().bool("tinted", "Tinted", true).describedAs("Takes the box's dye color for the grid.");

    public BetterTooltips() {
        super(
                "better-tooltips",
                "Better Tooltips",
                "Shows container contents as a grid in their tooltips.",
                MeteorCategory.RENDER);
        on(Events.CONTAINER_TOOLTIP, this::onContainerTooltip);
    }

    private void onContainerTooltip(ContainerTooltip tooltip) {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        // The tooltip fires as the pointer hovers; one read a call, no state kept.
        if (when.get() != When.Always) {
            return;
        }
        tooltip.setPreview(true);
        tooltip.setTinted(tinted.get());
    }
}
