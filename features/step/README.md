# Step

## What it does

Allows you to walk up full blocks instantly: while you walk into a wall that is exactly one block
tall with room above it, the step's upward velocity is lifted to a jump impulse, which carries you
onto the block in one smooth motion. Meteor's active-when rules (always, only sneaking, only not
sneaking) and its safe step (no stepping while low on health) come along, and the climb velocity
scales with the height setting below one block.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/Step.java`
- the height, active-when and safe-step settings with Meteor's defaults, and the one-block
clearance check.

## Known gaps and how to test

Meteor raises the engine's step-height attribute, which makes the step truly instant and silent
(movement-shape hooks, P-16); the port's assist is a powered climb, visible and jump-paced. Safe
step checks your health only - Meteor also simulates stepping toward end crystals, which needs the
explosion-damage walk the facade can't do for the player yet. **Testing:** enable the module and
walk into a one-block wall: you climb it in one motion; raise the health threshold above your
health and confirm stepping stops.
