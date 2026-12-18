# Liquid Interact

Allows you to interact with liquids.

Mirrors Meteor's `LiquidInteract` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/LiquidInteract.java).

## What it does

The game's interaction ray passes through water and lava and lands on the solid block behind, so
you can't place against a liquid's surface. The port walks the view direction out to the
interaction range; when the first non-air cell on the path is a liquid while the crosshair's own
ray missed (nothing solid in reach), a right click places against that liquid cell, entering by
the face the ray came in through, with an overlay box over the target.

## Port status: PARTIAL

Meteor lets the game's ray return liquid hits itself and routes the use event, both hands
included. The port can't change the game's ray or intercept the use yet (docs/meteor/PATCHES.md,
P-41 mining control), so it sends its own placement on the click and the game's own use runs
alongside as usual.

## Testing

On your own server: stand at the edge of a pond, aim at the water surface, right click with
blocks — one lands against the liquid face where vanilla would target the bottom. Aim at solid
ground and confirm the game's own interaction is untouched.
