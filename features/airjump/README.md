# AirJump

## What it does

Lets you jump in the air: a fresh press of the jump key while airborne jumps again from wherever
you are (detected as an edge on the movement event), and with **Maintain level** on, holding jump
keeps hopping on the same Y level - each sneak press lowers that level by one. Skips while on
ground, dead, or with a screen open.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/AirJump.java`
- jump-from-air, maintain-level and the sneak-lowering all behave as in Meteor.

## Known gaps and how to test

Meteor also stops the jumps while Freecam drives the camera; the port has no cross-module checks.
**Testing:** join a world, enable the module in Movement, jump, then press jump again mid-air - you
rise again. Turn on Maintain level, hold jump while falling off a cliff and watch the hops stay on
one Y level; tap sneak while airborne and the hold level drops by one.
