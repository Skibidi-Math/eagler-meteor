package meteorport.features.inventoryhud;

import incari.framework.game.ItemView;
import incari.framework.hud.Anchor;
import incari.framework.hud.HudCanvas;
import incari.framework.hud.HudElement;
import incari.framework.hud.Tone;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.SlotView;

/**
 * Inventory HUD: draws your inventory on the HUD.
 *
 * <p>The four rows (main inventory, then hotbar) are drawn from the player's slots: each
 * non-empty slot's icon through {@code HudCanvas.item}, with the stack count text at the
 * cell's corner since the facade's item views are shared per item id and carry no per-slot
 * count or damage.
 *
 * <p>Known gaps (PARTIAL): durability bars and enchantment glints would need per-slot item
 * views ({@code SlotView} carries durability as numbers but the canvas draws the game's own
 * decorations only from a full item view), and there's no drag interaction, Meteor's element
 * is view-only too but draws real stacks.
 */
public final class InventoryHUD extends MeteorModule {

    private static final int CELL = 18;
    private static final int PAD = 2;

    public InventoryHUD() {
        super("inventoryhud", "Inventory HUD", "Draws your inventory on the HUD.", MeteorCategory.HUD);
        hud(new Grid());
    }

    private final class Grid extends HudElement {

        private Grid() {
            super("grid", "Inventory", Anchor.TOP_RIGHT, 4, 4);
        }

        @Override
        public boolean isVisible() {
            MeteorGame game = meteor();
            return game != null && game.self() != null;
        }

        @Override
        public boolean isPlaceable() {
            return true;
        }

        @Override
        public int width(HudCanvas canvas) {
            return 9 * CELL + PAD * 2;
        }

        @Override
        public int height(HudCanvas canvas) {
            return 4 * CELL + PAD * 2;
        }

        @Override
        public void draw(HudCanvas canvas) {
            canvas.fill(0, 0, width(canvas), height(canvas), Tone.BACKGROUND);
            MeteorGame game = meteor();
            SelfView self = game == null ? null : game.self();
            for (int row = 0; row < 4; row++) {
                for (int column = 0; column < 9; column++) {
                    int index = row == 3 ? column : 9 + row * 9 + column;
                    drawSlot(canvas, self, index,
                            PAD + column * CELL, PAD + row * CELL);
                }
            }
        }

        private void drawSlot(HudCanvas canvas, SelfView self, int index, int x, int y) {
            if (self == null) {
                if (canvas.editing() && index == 0) {
                    ItemView sample = system().game().item("minecraft:diamond_sword");
                    if (!sample.isEmpty()) {
                        canvas.item(sample, x + 1, y + 1, false);
                    }
                }
                return;
            }
            SlotView slot = self.slot(index);
            if (slot.empty()) {
                return;
            }
            ItemView view = system().game().item(slot.itemId());
            if (view.isEmpty()) {
                return;
            }
            canvas.item(view, x + 1, y + 1, false);
            if (slot.count() > 1) {
                String count = Integer.toString(slot.count());
                canvas.text(count, x + CELL - canvas.textWidth(count) - 2, y + CELL - canvas.lineHeight() - 1, Tone.TEXT);
            }
        }
    }
}
