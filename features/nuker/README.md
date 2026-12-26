# Nuker

Breaks every block around you. Status: PARTIAL (no packet or interact mode choice, no block list).

Mirrors Meteor's `Nuker` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/Nuker.java).

## What works

- Shape scan (sphere with range, uniform cube) into a reusable bounded list, sorted by the chosen order (closest, furthest, top down); up to the per-tick cap get a PRIORITY_HIGH rotation and a swing each active tick, paced by the delay. Flatten stays above the floor line, Smash takes only hardness-0 blocks, and the best target is boxed on the world canvas.

- The batch is broken with destroy packets: instant in creative and for hardness-0 blocks, otherwise one block at a time.

## Gaps

- No packet or interact mode choice. The mode filters stand in for the block blacklist.

## Testing

Creative, in a dirt field: enable the module and the dirt around you disappears.
