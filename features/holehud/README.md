# Hole HUD

Tells you how safe the hole you're standing in is. Status: FULL.

Mirrors Meteor's `HoleHud` (src/main/java/meteordevelopment/meteorclient/systems/hud/elements/HoleHud.java).

## What works

- Reads the 3x3 cells around your feet each tick: the count of open ring cells decides the size (sealed 1x1, two openings 2x1, five 2x2, more is open ground) and whether every wall is blast-proof (obsidian, bedrock, crying obsidian, netherite block) decides safe versus unsafe. The text is rebuilt only when the verdict changes; hidden outside a world.

## Gaps

- Meteor's element draws the hole as a colored floor plan; the port's line says the same thing in words. Blocks around unloaded cells count as open, the safe direction.

## Testing

Dig a 1x1 hole two deep into the ground, stand in it, enable the element: it should read 1x1 (unsafe on dirt). Wall it with obsidian: the verdict flips to safe. Climb out to open ground and it says so.
