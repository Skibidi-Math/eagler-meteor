# Jesus

## What it does

Walks on liquids like Jesus: with a water or lava mode of Solid, the module keeps your feet at the
liquid surface - while you touch the liquid, every step's downward velocity is lifted to the
surface pace, and for a few ticks after you leave it the same lift holds while liquid still sits
below, so you glide across instead of sinking in. Sneaking or falling deeper than the dip height
lets you through on purpose, per Meteor's dip options.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/Jesus.java`
- the surface ride (Meteor's 0.11 lift), the post-surface hold, and both liquids' dip-on-sneak and
dip-on-fall settings with Meteor's height of 4.

## Known gaps and how to test

Meteor makes the liquid blocks solid through collision-shape hooks (P-16) and spoofs the on-ground
status for NCP (P-09); the port floats you at the surface instead, which the server can still see
as swimming. The dip-if-burning and dip-if-fire-resistant checks need status flags and effects the
facade doesn't expose (P-17), powder snow needs the collision hook, and the NCP bypass settings are
inert until P-09. **Testing:** enable the module and walk onto an ocean: you skate across the
surface; hold sneak mid-ocean and you sink; re-enable and try a lava lake in the Nether.
