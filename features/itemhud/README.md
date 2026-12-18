# Item HUD

Shows how many of an item you carry. Status: FULL-ish (held-slot modes are later steps).

Mirrors Meteor's `ItemHud` (src/main/java/meteordevelopment/meteorclient/systems/hud/elements/ItemHud.java).

## What works

- Draws the icon of the configured item id through `HudCanvas.item` and the total carried from the player view's count (inventory, both hands, armor), defaulting to the totem of undying like Meteor's. Count and icon are cached per item id; the count text is rebuilt only when it changes. Hidden when the item isn't carried, sample in the HUD editor.

## Gaps

- Meteor's modes (hide when none, count only the held slot, per-slot badges) are folded into the one total-count display; per-slot counts need richer slot reads on the canvas side.

## Testing

Enable it while carrying totems: the icon shows with your count. Put one in your offhand and drop the rest: the count follows. Set the item id to something you carry none of and the element hides.
