# Sneak

## What it does

Sneaks for you: while the module is on, the sneak key is latched down every tick, so you crouch and
walk slowly without holding anything - the vanilla path, exactly what Meteor's Vanilla mode does.
The latch only lasts while the module runs, so nothing sticks after you disable it.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/Sneak.java`
- Vanilla mode's hold-the-key behaviour.

## Known gaps and how to test

Packet mode sends the sneak command packets without crouching your client, which needs packet
construction (P-09) - choosing it runs the vanilla behaviour instead. Meteor also skips sneaking
while the fly ability is on; the facade can't read that flag yet (P-17), so the module sneaks in
creative flight too. **Testing:** enable the module on the ground: you crouch immediately and walk
at sneak pace; disable it and confirm you stand back up without pressing anything.
