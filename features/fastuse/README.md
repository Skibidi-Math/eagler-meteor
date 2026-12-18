# FastUse

Allows you to use items at very high speeds.

Mirrors Meteor's `FastUse` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/FastUse.java).

## What it does

Meteor shortens the game's item-use cooldown (the four ticks between placements) to the setting's
value, for every item (`mode` All) or for the comma-separated item ids (`mode` Some), with
blocks behind their own switch. The port exposes the same settings and computes the same
cooldown value through `FastUse.cooldownFor(heldItemId)` — the decision the adapter will apply
once the hook lands.

## Port status: PARTIAL (guarded no-op)

The game's use cooldown isn't writable from the facade yet (docs/meteor/PATCHES.md, P-41 mining
and item-use control), so nothing applies the value in game. Enabling the module with `blocks`
on notes the gap. The behaviour is already specified and testable at the unit level.

## Testing

Nothing changes in game until P-41 lands, by design. Unit-test `cooldownFor`: 0 with mode All
and the cooldown at 0, the listed item's cooldown in Some mode, and 4 (vanilla) for anything
else in Some mode.
