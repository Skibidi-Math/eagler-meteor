# FakePlayer

Spawns a client-side fake player for testing usages.

Mirrors Meteor's `FakePlayer` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/FakePlayer.java).

## What it does

Meteor builds a client-side player entity from your session's profile and adds it to the world
locally: perfect for testing auras, hitboxes and rendering without a second account. The module
carries Meteor's settings — the fake player's name, whether to copy your inventory onto it, and
its starting health — behind a Spawn action.

## Port status: PARTIAL (guarded no-op)

The facade can't add entities to the world yet (docs/meteor/PATCHES.md, P-18 entity spawning).
The Spawn action reports the gap instead of pretending: nothing is spawned, and the settings
keep their values for the day the hook lands. Nothing crashes; nothing desyncs.

## Testing

Enable the module, press the Spawn action in the settings screen, and confirm the corner message
explains the missing hook rather than any entity appearing. Once P-18 lands, the same action
should spawn the named fake player with the copied inventory and health.
