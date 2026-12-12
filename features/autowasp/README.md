# AutoWasp

## What it does

Follows a player through the air on an elytra: with an elytra on your chest, the module picks the
nearest valid player as its target and, once you're airborne, sets every physics step's velocity
straight at the target (their motion predicted in, the offset applied, the descent lifted when they
stand near the ground). On the ground it hops to get you airborne. On target loss it toggles,
picks a new target or disconnects, per **Action on target loss**.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/AutoWasp.java`
- targeting rules (friends option), the straight-line velocity algebra with prediction, the
avoid-landing lift and the loss actions.

## Known gaps and how to test

Starting the glide needs the elytra-start command packet (hook P-09): the port jumps and steers,
but the glide itself begins by vanilla means (a firework or another module). Gliding is inferred
from an elytra on the chest while airborne (no gliding flag on the facade, P-17), the offset vector
became three decimal settings, and the corner-exact landing avoidance samples the block under the
target's centre. **Testing:** wear an elytra, enable the module near a friend, boost yourself with
a firework and confirm you track them; have them stand still and watch you hover above their block.
