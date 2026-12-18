# ReverseStep

## What it does

Allows you to fall down blocks at a greater speed: while you stand on the ground and walk (without
jumping), and a floor exists within the fall distance below you, the step's downward velocity is
set to the fall speed - you sink off ledges and down stairs instead of stepping down. Beds don't
trigger it, so you don't dive into your bed.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/ReverseStep.java`
- the ground-and-moving trigger, the fall-speed snap and the bed guard.

## Known gaps and how to test

The vehicle half (snapping vehicles down too) needs the vehicle move hooks (P-15); the ground
search samples your centre column and the box corners rather than the engine's full collision scan,
and Meteor's ladder-suppression flag is approximated with the facade's climbing flag. **Testing:**
enable the module and walk down a staircase - you drop each step quickly instead of stepping down;
stand on a bed and confirm Reverse Step leaves you alone.
