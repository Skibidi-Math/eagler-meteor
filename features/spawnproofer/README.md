# Spawn Proofer

Spawn proofs the unlit areas around you. Status: PARTIAL (candidate cells place; the light read needs the world-light hook, P-33).

Mirrors Meteor's `SpawnProofer` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/SpawnProofer.java).

## What works

- Scans the range for spawnable cells (air over a full solid floor, standing room of two air blocks), picks a torch (or slab) from the hotbar, turns with a PRIORITY_HIGH rotation toward the floor, and places through `self().useBlock` on the floor's up face. A box marks the cell; the delay paces placements.

## Gaps

- The light level: Meteor reads the block's sky and block light and skips anything already bright enough; the port has no light read, so every candidate cell is proofed (wasteful but right in direction) and the light-threshold setting stays dormant until the world-light hook (P-33) lands. The block list becomes the torch-first choice.

## Testing

Stand in a fresh dark cave floor with torches, enable the module: the nearest two-air-block candidates get torches on their floors, one per delay. After P-33 only the genuinely dark cells should be touched.
