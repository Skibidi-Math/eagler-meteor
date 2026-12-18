# FastClimb

## What it does

Allows you to climb faster: while you climb a ladder or vine and push into it (movement keys or
jump), the step's upward velocity is pinned to the climb speed, so you go up at a steady pace of
your choosing instead of the vanilla ~0.118 per tick.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/FastClimb.java`
- the climb-speed mode with Meteor's 0.2872 default; the climb-intent check uses the movement keys
plus the facade's climbing flag.

## Known gaps and how to test

Timer mode speeds the whole game up while climbing and needs the tick-rate hook (P-13); the setting
is there and does nothing until it lands. Meteor's climb trigger reads the engine's
horizontal-collision and jumping flags (P-17), so very close calls (standing still while colliding
with the ladder) don't trigger here. **Testing:** find a ladder, enable the module and hold W
against it - you climb at the configured pace; try the timer setting to confirm it does nothing
yet.
