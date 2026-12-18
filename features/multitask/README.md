# Multitask

Lets you use items and attack at the same time.

Mirrors Meteor's `Multitask` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/Multitask.java).

## What it does

Meteor's mixin lets the game's attack go through while an item is being used, so you can eat and
swing at once. The module carries Meteor's setting — `attacking-entities`, whether entity
attacks pass while an item is in use — and exposes it as the query the adapter reads.

## Port status: PARTIAL (guarded no-op)

The attack-while-using guard sits in the client's item use logic, which the facade doesn't reach
yet (docs/meteor/PATCHES.md, P-41 mining and item-use control). `Multitask.attackingEntities()`
is the decision the adapter will apply once the hook lands; in game the module changes nothing.

## Testing

Nothing changes in game until P-41 lands, by design. Unit-test `attackingEntities`: true while
the module is on and the setting is on, false when either is off.
