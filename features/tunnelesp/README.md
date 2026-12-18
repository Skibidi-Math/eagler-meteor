# Tunnel ESP

Highlights the two-way tunnels ice boats and highways travel.

Mirrors Meteor's `TunnelESP` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/TunnelESP.java).

## What works

- Meteor's tunnel shape, read from the facade's blocks: a cell you can walk in (solid floor, air
  at the feet and head, a block over the head), with both sides of one axis walkable-in and both
  sides of the other fully walled, no side part-blocked.
- A radius scan every scan-interval ticks around the player (Meteor searches whole chunks on
  background threads), drawn as one box per cell.

## Known gaps (hooks)

- Meteor joins neighbouring tunnel cells into one box and searches chunks off-thread with
  per-chunk caches; the port scans on the game thread and draws each cell, which touches its
  neighbours but keeps the seams.
- Meteor's height setting (a low box over the floor) can't draw, because the canvas takes whole
  block corners.

## Testing

Dig a 2-high, 1-wide tunnel with solid walls and floor, at least two blocks long, and check its
cells highlight. Open one side up into a room and check the cells drop out.
