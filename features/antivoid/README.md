# AntiVoid

## What it does

Attempts to prevent you from falling into the void: while your feet sit in the band just below the
world floor (fifteen blocks deep at most), **Jump** mode jumps you back up and **Flight** mode
keeps you hovering by zeroing the downward velocity of every step. The world floor is -64 in the
overworld, 0 elsewhere.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/AntiVoid.java`
- the depth band and both modes follow Meteor; Flight mode hovers in place instead of toggling the
Flight module.

## Known gaps and how to test

Meteor's Flight mode enables its own Flight module; the port has no cross-module access, so it
hovers instead. The dimension floor is a fixed table - a custom minimum build height confuses it.
**Testing:** enable the module and walk off the edge of the world: you should jump/hover instead of
falling away. Try both modes, and note you still fall once you pass fifteen blocks below the floor.
