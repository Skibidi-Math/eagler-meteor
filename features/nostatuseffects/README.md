# No Status Effects

Blocks specified status effects.

Mirrors Meteor's `NoStatusEffects` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/NoStatusEffects.java).

## What it does

Meteor keeps the listed effects from touching the player client-side, so levitation, jump boost,
slow falling and dolphin's grace never move you against your will. The module ships the effect
switches — the same four defaults as Meteor — and the decision `NoStatusEffects.shouldBlock(name)`
the adapter will apply once the hook lands.

## Port status: PARTIAL (guarded no-op)

The facade can't suppress a status effect yet (status effect access, docs/meteor/PATCHES.md,
P-43), so nothing is blocked in game. Matching is on the effect view's display names, which
follow the client's language until effect ids are readable.

## Testing

Nothing changes in game until P-43 lands, by design. Unit-test `shouldBlock`: levitation, jump
boost, slow falling and dolphin's grace return their switches' values; anything else returns
false; a null name returns false.
