# HighJump

## What it does

Makes you jump higher than normal: your jump's upward velocity is multiplied by **Jump
multiplier** - 2 jumps roughly twice as high, 0.5 turns your hops into flutters. The port catches
the jump on the first physics step that leaves the ground with the vanilla jump impulse and scales
it there, the same point in the engine where Meteor's jump-multiplier event fires.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/HighJump.java`
- the multiplier setting and its default of 1, applied at the jump.

## Known gaps and how to test

Meteor multiplies the jump the moment the engine builds it, so it also covers jumps made while
riding or by status effects; the port sees only the player's own first airborne step, which covers
normal jumping - the case the module exists for. **Testing:** enable the module with Jump
multiplier 2 on flat ground: a normal hop should land your head a block higher than usual; set 0.5
and confirm barely-lifting hops.
