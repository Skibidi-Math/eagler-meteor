# Ghost Hand

Opens containers through walls.

Mirrors Meteor's `GhostHand` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/GhostHand.java).

## What it does

While the crosshair is not already on a container, the port walks the view direction cell by
cell out to the interaction range; when the first container block on the path sits behind
something (the crosshair's own ray stopped before it), the module opens it with an interaction
against its top face and swings. Sneaking pauses it, as in Meteor's `not-while-sneaking`.

## Port status: PARTIAL

Meteor replaces the game's whole use action from inside its item-use event, one interaction per
click, both hands tried. The port can't intercept the game's use yet (docs/meteor/PATCHES.md,
P-41 mining control), so the module sends its own interaction each tick the walk finds a
container behind a wall, and stands aside when the crosshair already reaches one.

## Testing

On your own server: build a chest behind a one-block wall, aim through the wall and enable the
module — the chest opens. Aim directly at a chest with nothing between: the module stands aside
and the game handles the click. Hold sneak and confirm it pauses.
