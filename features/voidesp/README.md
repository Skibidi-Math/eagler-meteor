# Void ESP

Marks the holes in the bedrock that lead to the void, including the Nether roof's.

Mirrors Meteor's `VoidESP` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/VoidESP.java).

## What works

- A column scan every scan-interval ticks: a hole is a column whose lowest `hole-height` blocks
  at the world's floor are not bedrock, drawn as a box.
- The Nether roof check at y 127, on by default; the End is skipped, as Meteor does.

## Known gaps (hooks)

- The facade has no world min-y read (P-48), so the port takes the vanilla floor heights: y -64
  in the overworld, y 0 in the Nether. Worlds with custom heights (datapacks, modded servers)
  are out until `WorldView` grows a min-y.

## Testing

In the Nether, fly along the roof and check holes in the ceiling highlight; find a bedrock hole
to the void and check the floor box draws. In the End, check nothing draws.
