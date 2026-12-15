# Spider

## What it does

Allows you to climb walls like a spider: while you push against a wall, the step's upward velocity
is pinned to the climb speed, so you walk up any vertical surface at a steady pace. The port finds
the wall by reading the blocks in front of you along your motion (at your feet and one block up),
which matches Meteor's horizontal-collision trigger for the ordinary walk-into-a-wall case.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/Spider.java`
- the climb-speed setting with Meteor's 0.2 default and the velocity cap (never pushes you past
speed once you're moving up).

## Known gaps and how to test

Meteor reads the engine's horizontal-collision flag directly (P-17); the port infers contact from
block reads, so grazing a wall at a very shallow angle - colliding without a block squarely ahead -
climbs a tick late. Climbing while inside water or lava is left to vanilla, as in Meteor.
**Testing:** enable the module and walk into any wall: you rise at the configured pace; look at a
corner and note the climb continues around it.
