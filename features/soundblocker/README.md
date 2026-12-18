# Sound Blocker

Cancels out selected sounds. Status: PARTIAL (guarded; needs the sound hook, P-23).

Mirrors Meteor's `SoundBlocker` (src/main/java/meteordevelopment/meteorclient/systems/modules/misc/SoundBlocker.java).

## What works

- The comma-separated sound-id list setting and the predicate `shouldBlock(String)` - exact match on the full id (`minecraft:entity.creeper.primed`) - which is what the sound hook calls once it lands. No listeners, no throws.

## Gaps

- Meteor fires `PlaySoundEvent` from its `SoundSystemMixin` right before the sound engine starts an instance and cancels the listed ones. Nothing in the port's facade sees a sound being played yet (no sound hook, P-23), so nothing is blocked in game.

## Testing

Nothing changes until P-23, by design. Unit-test `shouldBlock`: disabled means false, an exact id on the list means true, a different id false. After the hook, a creeper's prime hiss should be silent with the default example id.
