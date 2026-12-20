# Vein Miner

Mines a whole vein of the block you start breaking. Status: PARTIAL (marks the vein; the destroy sequence needs mining control, P-41).

Mirrors Meteor's `VeinMiner` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/VeinMiner.java).

## What works

- Watches your crosshair block: when its type matches the chosen family (stone family, dirt family, or whatever you're aiming at), it flood-fills the neighbours of the same id up to the depth setting into a bounded 128-entry buffer, then works the blocks nearest first with a PRIORITY_HIGH rotation and a swing, skipping ones already gone; the vein draws on the world canvas.

## Gaps

- Meteor starts the vein from the real StartBreakingBlock event and mines each block through the game's break sequence; the port picks the seed from the crosshair and marks targets, and the destroy packets need the mining-control hook (P-41, Meteor's `ClientPlayerInteractionManagerMixin`). The block list becomes the family choice.

## Testing

Aim at one coal ore in a vein, enable the module: the whole connected vein outlines at once and your rotation steps through it nearest first. Break the marked ore by hand; the cursor advances.
