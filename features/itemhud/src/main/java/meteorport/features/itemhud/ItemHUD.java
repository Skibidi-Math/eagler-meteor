package meteorport.features.itemhud;

import incari.framework.game.ItemView;
import incari.framework.game.PlayerView;
import incari.framework.hud.Anchor;
import incari.framework.hud.HudCanvas;
import incari.framework.hud.HudElement;
import incari.framework.hud.Tone;
import incari.framework.setting.StringSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Item HUD: shows how many of an item you carry.
 *
 * <p>Meteor's element draws one item's icon and its count (with modes for when you have
 * none); the port draws the icon of the configured item id through {@code HudCanvas.item} and
 * the total carried (inventory, both hands, armor) from the player view's {@code count}.
 * The item is a text setting (profile config until the settings screen renders text), the
 * default totem of undying like Meteor's.
 */
public final class ItemHUD extends MeteorModule {

    private final StringSetting item = settings()
            .add(new StringSetting("item", "Item", "minecraft:totem_of_undying"))
            .describedAs("The item id to count; edit through the profile config until text settings render.");

    private String cachedId = "";
    private ItemView cachedView;
    private int cachedCount = -1;

    public ItemHUD() {
        super("itemhud", "Item HUD", "Shows the count of an item you carry.", MeteorCategory.HUD);
        // onTick is the only place the count is refreshed; without this the HUD never draws one.
        tickEveryTick();
        hud(new Counter());
    }

    @Override
    protected void onTick() {
        String id = item.get();
        if (!id.equals(cachedId)) {
            cachedId = id;
            cachedView = null;
        }
        PlayerView player = system().game().player();
        if (player == null) {
            cachedCount = -1;
            return;
        }
        int count = player.count(cachedId);
        if (count != cachedCount) {
            cachedCount = count;
        }
    }

    private ItemView view() {
        if (cachedView == null) {
            cachedView = system().game().item(cachedId.isEmpty() ? "minecraft:totem_of_undying" : cachedId);
        }
        return cachedView;
    }

    private final class Counter extends HudElement {

        private Counter() {
            super("count", "Item count", Anchor.TOP_RIGHT, 4, 4);
        }

        @Override
        public boolean isVisible() {
            return system().game().player() != null;
        }

        @Override
        public int width(HudCanvas canvas) {
            ItemView view = view();
            int width = view.isEmpty() ? 0 : 18;
            int count = cachedCount < 0 ? 0 : cachedCount;
            if (count > 0 || canvas.editing()) {
                width += canvas.textWidth(Integer.toString(Math.max(count, 1))) + 2;
            }
            return width == 0 ? 18 : width;
        }

        @Override
        public int height(HudCanvas canvas) {
            return 18;
        }

        @Override
        public void draw(HudCanvas canvas) {
            ItemView view = view();
            int count = cachedCount;
            if (canvas.editing() && (view.isEmpty() || count <= 0)) {
                ItemView sample = system().game().item("minecraft:totem_of_undying");
                if (!sample.isEmpty()) {
                    canvas.item(sample, 0, 1, false);
                    canvas.text("3", 19, 6, Tone.TEXT);
                }
                return;
            }
            if (view.isEmpty()) {
                return;
            }
            canvas.item(view, 0, 1, false);
            if (count > 0) {
                canvas.text(Integer.toString(count), 19, 6, Tone.TEXT);
            }
        }
    }
}
