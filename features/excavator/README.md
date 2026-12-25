# Excavator

Clears a selection you draw in the world. Status: PARTIAL (breaks what's in reach; doesn't walk).

Mirrors Meteor's `Excavator` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/Excavator.java).

## What works

- Right-click two corners. The module breaks the blocks of the box that are within reach, top down, then stops or, with keep-active, waits for the next selection.

## Gaps

- Meteor hands the selection to Baritone, which also walks to the blocks. Selection comes from the crosshair raycast.

## Testing

Creative: enable, right-click two corners of a small dirt wall; it disappears.
