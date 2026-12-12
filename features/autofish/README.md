# AutoFish

Automatically fishes for you.

Mirrors Meteor's `AutoFish` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/AutoFish.java).

## What it does

The port runs Meteor's state machine as far as the facade reaches: it picks the best usable rod
(selected slot first, then hotbar, then offhand; enchantments scored, rods at the anti-break
durability floor skipped), casts it with a use, reels in with a second use once the bobber has
been out for the reel delay, and casts again after the cast delay, with the variance settings
jittering both delays.

## Port status: PARTIAL

The client's fishing hook state — the bobber's FishHookState and whether a fish is hooked —
isn't on the facade (docs/meteor/PATCHES.md, P-39 fishing hook state), so a bite can't be seen.
The port times the reel instead of reacting to one; a real bite reacts within the reel delay
rather than Meteor's short catch delay.

## Testing

On your own server: face water with a rod and enable the module — it casts, waits the reel
delay, reels, and casts again; fish still come in on the timed schedule. Swap in an unbreaking
rod and confirm it wins over a plain one. Turn anti-break on with a nearly broken rod and
confirm it isn't cast.
