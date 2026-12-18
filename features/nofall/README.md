# NoFall

## What it does

Attempts to prevent you from taking fall damage. The always-on half resets your fall distance every
tick you fall, so the client never counts a fall while the module holds. The bucket clutch
(**Place** mode) is the working recovery: past the danger threshold it finds a water bucket in the
hotbar, queues your rotations toward the ground under you, places the water there, and scoops it
back up once you've landed. **Air place** mode drops a block straight under your feet instead,
before damage or before death per its option.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/NoFall.java`
- the fall-distance reset, the AirPlace thresholds (before damage / before death) and the bucket
clutch's place-then-scoop cycle with Meteor's speed and fall gates.

## Known gaps and how to test

Packet and NoGround modes rewrite the on-ground flag inside the move packets, which needs packet
construction (hook P-09) - until then both run the fall-distance reset. Anti-bounce on slime blocks
and beds needs a landing hook (P-16), the placed-item choice is folded to the water bucket, and
anchoring (centring the player) needs a position setter. **Testing:** enable Packet mode and jump
off a small cliff - you land without damage. Switch to Place with a water bucket, then dive off a
tall cliff: water should appear under you and be scooped up after you land.
