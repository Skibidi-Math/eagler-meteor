# Inventory Tweaks

Sorts your inventory. Status: FULL-ish (player inventory only; containers need P-27).

Mirrors Meteor's `InventoryTweaks` (src/main/java/meteordevelopment/meteorclient/systems/modules/misc/InventoryTweaks.java).

## What works

- Sorts the player's own inventory (hotbar plus main, slots 0-35) selection-sort style: each pass puts the smallest item id (ties by count) into the next position with one `InvUtils.move` swap, one move per sorting-delay tick, so the server sees a human pace. A sort runs from the settings screen's Sort button or while auto sort is on, at its interval.

## Gaps

- Container screens (steal/dump, chest sorting) need the container hook (P-27); xcarry, anti-drop and auto-drop are click/scroll interceptors on screens the facade doesn't expose; the middle-click trigger becomes the settings action plus the auto-sort interval.

## Testing

Scatter random items across your inventory, press Sort in the settings: the stack shuffle one swap per delay tick until everything sits grouped by id, hotbar first. Toggle auto sort with a short interval and pick up new junk: it re-sorts on its own.
