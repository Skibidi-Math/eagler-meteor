# Excavator

Clears a selection you draw in the world. Status: PARTIAL (marks and turns; digging needs mining control, P-41).

Mirrors Meteor's `Excavator` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/Excavator.java).

## What works

- Right-click a first corner with the crosshair on a block, right-click a second one, and the module walks the box every tick: next breakable block (top down, nearest first), PRIORITY_HIGH rotation to it, swing, and the selection plus target drawn on the world canvas. Empty box stops or, with keep-active, waits for the next selection.

## Gaps

- Meteor hands the selection to Baritone, which digs with the game's full break sequence; the continuous destroy packets need the mining-control hook (P-41). Until then, break the marked blocks by hand while the module points. Selection comes from the crosshair raycast instead of Baritone's renderer.

## Testing

Enable the module, right-click two opposite corners of a dirt wall: the box outlines, one block is marked and aimed at per tick. Break the marked block by hand; the mark moves to the next.
