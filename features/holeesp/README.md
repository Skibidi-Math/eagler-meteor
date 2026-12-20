# Hole ESP

Highlights the holes you would take less damage in: 1x1 and 2x1 cells floored in bedrock,
obsidian, or both.

Mirrors Meteor's `HoleESP` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/HoleESP.java).

## What works

- A scan of the blocks around the player every scan-interval ticks: a hole is an empty cell over
  a solid full-cube floor with `min-height` cells of air above, with solid full-cube walls all
  round. Doubles record the pair of cells beside each other whose shared wall stands open and
  whose outer walls hold, once per pair.
- Classification by the floor and walls the cell owns: all bedrock, all obsidian, or mixed, each
  in its own color, with an ignore-own setting for the hole you stand in.

## Known gaps (hooks)

- Meteor only counts walls blasts can't break (blast resistance 600 and up, the unbreakable ones
  bedrock); the facade's blocks carry no blast resistance, so any solid full cube walls a hole
  here and a deepslate-walled dip shows where Meteor shows nothing.
- Meteor draws a flat quad at the top of the hole with gradient walls; the canvas takes whole
  block corners, so the port draws a full-cell box with edges and fill. Same data, coarser
  shape.
- Webs inside holes aren't told apart from other walls (the block's hardness isn't read).
- A double is classed per cell, not per pair, so a bedrock-and-obsidian pair shows as two mixed
  cells where Meteor shows one.

## Testing

Dig a 1x1x3 hole to bedrock and stand near it; the cell should highlight green. Line the walls
with obsidian and check the red, then mix and check orange. Dig a 2x1 hole for the doubles.
