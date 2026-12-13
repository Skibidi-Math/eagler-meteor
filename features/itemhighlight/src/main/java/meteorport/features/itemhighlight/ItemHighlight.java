package meteorport.features.itemhighlight;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ColorSetting;
import incari.framework.setting.StringSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Item Highlight: highlights chosen items in GUIs, Meteor's ItemHighlight.
 *
 * <p>The port keeps Meteor's shape: a list of item ids to highlight and the color to wash them
 * with. The list is a comma-separated setting until the settings screen learns lists, checked
 * against the full item ids ({@code minecraft:totem_of_undying}), and the color is what the
 * highlight draws with.
 *
 * <p>Known gaps against Meteor 1:1: the highlight itself. Meteor tints each matching slot from
 * its container-screen mixin the moment the GUI draws; the facade has no slot or container
 * drawing hook — no screen inventory access, no per-slot pass, nothing to repaint. The module
 * holds the settings so profiles stay close to Meteor's and the logic is one color lookup away
 * from working when the hook lands. Hooks: a container-screen slot render event (see the README).
 */
public final class ItemHighlight extends MeteorModule {

    private final StringSetting items = settings()
            .add(new StringSetting("items", "Items", "minecraft:totem_of_undying"))
            .describedAs("Item ids to highlight, separated by commas. The settings screen doesn't render "
                    + "text settings yet; edit the profile or leave the default.");

    private final BooleanSetting enabled = settings().bool("enabled", "Highlighting", true);
    private final ColorSetting color = settings().add(new ColorSetting("color", "Color", 0x32E119FF, true));

    public ItemHighlight() {
        super(
                "item-highlight",
                "Item Highlight",
                "Highlights the items you choose inside GUIs.",
                MeteorCategory.RENDER);
    }

    /**
     * The color a slot with {@code itemId} would draw, or 0: the one piece of the logic the
     * facade can hold, ready for the slot hook.
     */
    @SuppressWarnings("StringSplitter") // the setting is a plain comma list; entries are stripped below.
    public int colorFor(String itemId) {
        if (!enabled.get() || itemId.isEmpty()) {
            return 0;
        }
        for (String wanted : items.get().split(",")) {
            if (itemId.equals(wanted.strip())) {
                return color.get();
            }
        }
        return 0;
    }
}
