# Sprint

## What it does

Automatically sprints: every tick the sprint key is pressed for you when you qualify. **Strict**
mode keeps Meteor's vanilla rules - you must be pushing forward, have food to burn (or be in
creative) - and **Rage** mode sprints on any movement key, optionally even standing still
(**Sprint while stationary**). **Unsprint in water** leaves swimming alone, and screens open (chat,
chests) leave the sprint key to you, as Meteor defers to GUI Move.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/Sprint.java`
- both modes' movement rules, the food gate, the water and screen deferrals.

## Known gaps and how to test

**Keep sprint** and **Unsprint on hit** send sprint command packets around attacks, which needs the
pre-attack hook and packet construction (P-08 and P-09) - their settings are kept and inert. The
strict-mode wall check uses no collision flag (P-17), and riding rules don't apply (no vehicle
surface yet, P-15). **Testing:** enable the module and tap W briefly - you sprint; stop moving and
you stop sprinting; switch to Rage, stand still with Sprint while stationary on and confirm the
sprint state stays on.
