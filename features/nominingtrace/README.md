# No Mining Trace

Allows you to mine blocks through entities.

Mirrors Meteor's `NoMiningTrace` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/NoMiningTrace.java).

## What it does

Meteor filters the crosshair's block trace so mobs standing in front of a wall don't eat the
click: while a pickaxe (or any hand, per the setting) is up, the trace skips the blacklisted
entities. The module carries the settings — `only-when-holding-a-pickaxe` and the comma
separated entity blacklist — and the decision `NoMiningTrace.canWork(holdingPickaxe,
entityTypeId)` that the adapter will apply once the hook lands.

## Port status: PARTIAL (guarded no-op)

The port can't change the game's crosshair trace yet (docs/meteor/PATCHES.md, P-41 mining
control), so nothing applies the filter in game. Cancelling movement-status packets is not the
mechanism here and the module deliberately doesn't touch packets.

## Testing

Nothing changes in game until P-41 lands, by design. Unit-test `canWork`: false while the module
is off or without a pickaxe under the pickaxe-only rule, false for a blacklisted entity id, true
otherwise.
