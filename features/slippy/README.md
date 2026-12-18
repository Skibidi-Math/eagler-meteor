# Slippy

## What it does

Changes the base friction of blocks: while you stand on the ground, every step's horizontal
velocity is scaled by the **Friction** setting - below 1 sticks you to the floor (walk on glass
like it's soul sand), above 1 lets your momentum carry like ice, values near 1.1 give a long skate.
The friction applies after the game's own step, so it compounds with the block's real slipperiness.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/Slippy.java`
- the friction setting with Meteor's range (0.01-1.10) and default of 1.

## Known gaps and how to test

Meteor overrides the block's friction constant inside the engine, per block, with a whitelist or
blacklist (movement-shape hooks, P-16); the port has no block lists yet and smooths every block the
same way - set friction to 1 to pass everything through unchanged. **Testing:** enable the module,
set Friction to 0.2 and try to run: you crawl. Set 1.1, take a running start on flat ground and
watch yourself skate several blocks after you stop moving.
