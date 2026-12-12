# Auto Brewer

Brews the chosen potion for you while a brewing stand screen is open. Status: PARTIAL (needs container screen hook P-27).

Mirrors Meteor's `AutoBrewer` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/AutoBrewer.java).

## What works

- Detects the brewing screen (`self().openScreen()`), reports the gap once with the profile's potion choice and auto-close state, and resets when the screen closes. Nothing throws.

## Gaps

- The substance: Meteor reads `BrewingStandMenu` slots directly and drives bottles, water, nether wart and ingredients through container clicks. The facade moves slots only inside the player's own inventory, so the stand's slots are out of reach until the container screen hook (P-27) lands; the potion choice drives the state machine then.

## Testing

Open a brewing stand with the module on: a one-time notice should appear naming the potion it would brew. After P-27, load water bottles, nether wart and blaze powder and the stand should brew without clicks.
