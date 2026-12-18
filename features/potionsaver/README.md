# Potion Saver

Stops potion effects ticking when you stand still.

Mirrors Meteor's `PotionSaver` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/PotionSaver.java).

## What it does

Meteor freezes the durations of the good effects it lists (strength, absorption, resistance,
fire resistance, speed, haste, regeneration, water breathing, saturation, luck, slow falling,
dolphin's grace, conduit power, hero of the village) while you aren't moving, so a potion drunk
before a fight doesn't tick away while you wait. The module carries that default set and the
decision `PotionSaver.shouldFreeze(name)` for the adapter.

## Port status: PARTIAL (guarded no-op)

The freeze writes into the client's effect instances, which the facade can't reach yet (status
effect access, docs/meteor/PATCHES.md, P-43), so durations keep ticking in game. The stationary
check is live: the module watches the player's own motion each tick, so the query only says yes
while you actually stand still (and only when `only-when-stationary` demands it).

## Testing

Nothing changes in game until P-43 lands, by design. Unit-test `shouldFreeze` on the default
effect names while the module is on, and confirm it refuses while moving with
only-when-stationary on.
