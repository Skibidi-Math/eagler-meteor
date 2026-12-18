# Auto Shearer

Shears the sheep around you, saving the wool. Status: FULL (grown check off).

Mirrors Meteor's `AutoShearer` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/AutoShearer.java).

## What works

- Finds sheep in range, selects a shears slot from the hotbar (with the anti-break durability guard when enabled), turns toward the animal through the rotations manager, and uses the held item with the crosshair on it; a bounded cooldown table keeps one shear per sheep per window.

## Gaps

- Telling a grown sheep from a baby, and a sheared one from an unshorn one, needs entity age and flag reads (P-26); every sheep is sheared once per cooldown window.

## Testing

Hold shears, stand among sheep, enable the module: each sheep gets sheared once per window and wool drops. With anti-break on, shears one use from dying are skipped.
