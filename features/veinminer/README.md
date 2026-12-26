# Vein Miner

Mines a whole vein of the block you start breaking. Status: PARTIAL (starts after the first block breaks; fixed block families).

Mirrors Meteor's `VeinMiner` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/VeinMiner.java).

## What works

- When a block you dig breaks and matches the family, the connected blocks of that type (up to `Depth` steps, 128 at most) are boxed and broken nearest first, within reach.

## Gaps

- Meteor starts the vein from the start-breaking click. The block list is a family choice.

## Testing

Creative: dig one block of a dirt patch; the connected dirt disappears.
