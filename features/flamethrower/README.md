# Flamethrower

Ignites every alive piece of food. Status: FULL (baby filter off).

Mirrors Meteor's `Flamethrower` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/Flamethrower.java).

## What works

- Finds the nearest cookable animal (cows/mooshrooms, pigs, sheep/goat, chickens/rabbits - group toggles), selects a flint-and-steel slot (with the anti-break durability guard), turns toward it through the rotations manager, and uses the held item with the crosshair on it; the tick interval paces ignitions.
- Put-out-fire: when a target is burning and nearly cooked (low health), the module aims at its feet and swings to knock the fire out instead of igniting.

## Gaps

- The baby filter needs entity age reads (P-26); the toggle warns once and cooks everything. The put-out-fire rescue approximates Meteor's fire-state read with the burning flag plus health.

## Testing

Stand in a cow pen with flint and steel, enable the module: cows ignite one interval apart and cooked beef drops. Keep it running and the near-death burning ones get the fire knocked out.
