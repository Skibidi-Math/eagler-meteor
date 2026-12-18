# Auto Mount

Mounts the rideable entities you walk past. Status: FULL (saddle check off).

Mirrors Meteor's `AutoMount` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/AutoMount.java).

## What works

- Watches for rideable entities (horses/donkeys/mules/camels/skeleton and zombie horses, pigs, striders, llamas - group toggles) within range, turns toward the nearest through the rotations manager, and uses the held item with the crosshair on it, which the adapter resolves as the entity interaction.
- Skips riding while sneaking and while holding a spawn egg; the saddle check warns once per enable that it needs entity equipment reads (P-26) and then behaves as off.

## Gaps

- Meteor's `Mob.isSaddled()` check needs entity equipment reads (P-26); the port mounts unsaddled animals too. The rideable list becomes group toggles.

## Testing

Walk past a horse with the module on: it should turn to the animal and mount. With a spawn egg in hand or while sneaking it should stay quiet.
