# NoSlow

## What it does

Allows you to move normally when using objects that slow you. The working half compensates the
ground that slows you: while you stand on soul sand or stand inside a honey block, the step's
horizontal velocity is scaled back up by the exact factor the game took off (0.4), restoring your
normal pace in the same tick.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/NoSlow.java`
- the soul-sand and honey-block compensation with Meteor's defaults; the rest of the surface is
kept settings-only.

## Known gaps and how to test

The rest of the module lives in engine hooks the facade doesn't reach: using an item (no using-flag
on the player, P-17), cobwebs, berry bushes, slime-block bounce and the sneaking, hunger, slowness
and fluid drags (movement-shape hooks, P-16), and the web Timer mode (tick-rate hook, P-13). Those
settings are kept with Meteor's names and do nothing until their hooks land. **Testing:** enable
the module and run across a soul-sand path - your pace matches normal ground; stand in a honey
block and confirm the same. A bow while walking still slows you (the using-item gap).
