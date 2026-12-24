# Flamethrower

Ignites every alive piece of food. Status: PARTIAL (group toggles instead of the entity list, no baby filter).

Mirrors Meteor's `Flamethrower` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/Flamethrower.java).

## What works

- For the nearest cookable animal that isn't burning or standing in liquid: breaks grass at its feet, lights the block under it with flint and steel (anti-break aware) or a fire charge, then returns to the held slot. `Ignite delay` paces it, `Rotate` faces the block server-side.
- `Put out fire`: below 2 health, the fire blocks around the animal's feet are broken.

## Gaps

- The entity list is group toggles, and babies can't be told from adults (P-17).

## Testing

In a cow pen with flint and steel: cows ignite one delay apart, and the fire goes out just before a cow dies.
