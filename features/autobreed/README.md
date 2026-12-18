# Auto Breed

Feeds the animals around you so they enter love mode. Status: FULL (baby filter off).

Mirrors Meteor's `AutoBreed` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/AutoBreed.java).

## What works

- Finds passive animals in range (nearest first, friends excluded), selects the first hotbar slot holding food (`SlotView.isFood`), turns toward the animal through the rotations manager and uses the held item with the crosshair on it.
- A bounded 64-entry table remembers fed animals per window; continuous breeding re-feeds after the interval setting (default 6600 ticks, love mode plus cooldown).

## Gaps

- The baby/adult filter needs entity age reads (P-26), so babies get fed too.
- Food-per-animal matching becomes "any food item"; the entity list becomes the passive filter.

## Testing

On your own server: hold wheat, pen two cows, enable the module. Both should get fed and produce a calf; with continuous on, they are re-fed after the interval.
