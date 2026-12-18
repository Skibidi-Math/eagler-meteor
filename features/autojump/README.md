# AutoJump

## What it does

Automatically jumps: while you stand on the ground and aren't sneaking, **Jump** mode presses the
jump for you every tick and **Low hop** instead lifts the step's vertical velocity to the
configured height, giving a shallow endless hop. **Jump if** narrows it to when you sprint or to
when any movement key is held.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/AutoJump.java`
- both modes and all three jump-if conditions read the same input flags through the movement event;
LowHop writes the same velocity value on the physics step.

## Known gaps and how to test

No known behavior gaps. **Testing:** enable the module on flat ground - you bounce in place. Walk
forward and confirm the hops continue, switch Jump if to Sprinting and confirm the hops stop when
you walk but continue when you sprint, and try Low hop for the shallow variant.
