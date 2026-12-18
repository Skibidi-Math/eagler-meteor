# AutoEat

Automatically eats food.

Mirrors Meteor's `AutoEat` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/AutoEat.java).

## What it does

Meteor's thresholds start the meal: health plus absorption, hunger, either, or both (threshold
mode). The port picks the offhand's food first, then the hotbar and — with `search-inventory` —
the main inventory, skipping the blacklist (comma-separated item ids), keeps the use effectively
held by using the item every tick, and restores the old slot when the threshold recovers. While
eating, the combat auras (killaura, crystal aura, anchor aura, bed aura) are paused, as Meteor
does.

## Port status: PARTIAL

Thresholds, slot choice, blacklist and aura pausing work. Gaps: the food's nutrition and
saturation aren't readable through the facade, and whether the player is already eating needs
the item-use state hook (docs/meteor/PATCHES.md, P-28) — so the food-priority setting treats
every food the same and the port re-uses the item each tick the way a held key would. The
blacklist is one StringSetting until text lists render (the settings screen can't edit it yet).

## Testing

On your own server: starve yourself below the hunger threshold (16 by default) with steaks in
the hotbar — the meal starts and stops at the threshold, and the old slot comes back. Put a
golden apple in the offhand and blacklist nothing: the offhand food wins. Enable pause-auras
with killaura on and watch it toggle off during the meal.
