# Inventory HUD

Draws your inventory on the HUD. Status: PARTIAL (icons and counts; durability and glints need richer item views).

Mirrors Meteor's `InventoryHud` (src/main/java/meteordevelopment/meteorclient/systems/hud/elements/InventoryHud.java).

## What works

- Four rows (main inventory, then hotbar) drawn from the player's slots: each non-empty slot's icon through `HudCanvas.item`, with the stack count text at the cell's corner since the facade's item views are shared per item id and carry no per-slot count. Sample icon in the HUD editor.

## Gaps

- Durability bars and enchantment glints need per-slot item views (`SlotView` carries durability as numbers, but the canvas draws the game's own decorations only from a full item view); there's no drag interaction - Meteor's element is view-only too but draws real stacks.

## Testing

Enable it with a mixed inventory: icons and counts should mirror your inventory rows. Move items around in the real inventory and the element follows within a refresh. Drag it in the HUD editor.
