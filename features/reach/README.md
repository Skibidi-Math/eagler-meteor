# Reach

Gives you super long arms.

Mirrors Meteor's `Reach` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/Reach.java).

## What it does

Meteor adds up to a block each to the game's block and entity interaction ranges. The port
carries the two settings (`extra-block-reach`, `extra-entity-reach`) and the note Meteor shows
in its settings widget: on vanilla servers you may give yourself up to 4 blocks of additional
reach for specific actions — interacting with block entities (chests, furnaces, and so on) or
with vehicles. This does not work on paper servers.

## Port status: PARTIAL (guarded no-op)

Nothing applies the ranges yet: the facade has no reach control (interaction range,
docs/meteor/PATCHES.md, P-40). `Reach.blockReach()` and `Reach.entityReach()` are the extra
distances the adapter will apply once the hook lands; in game the module touches nothing.

## Testing

In game, nothing changes until P-40 lands — by design. Unit-test the two getters: the setting's
value while the module is on, 0 while it is off.
