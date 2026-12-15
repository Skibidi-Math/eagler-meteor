# Ambience

Holds the sky to the weather and time you choose, on your client, and shows resource packs' custom skies. Status: FULL-ish.

Mirrors Meteor's `Ambience` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/Ambience.java).

## What works

- Weather choice (world's / clear / rain / thunder / snow) held per tick through `Game.overrideSky`, on this client only.
- Custom time of day (0-23999 ticks) held the same way; disabling restores the server's weather and time (`overrideSky(null, -1)`).
- Pack sky brightness through `Game.showPackSkies`, for packs that bring OptiFine-style skies.

## Gaps

- Meteor's real module recolors the sky, clouds, grass, water, fog and lightning through render mixins; the facade has no color-override surface, so the per-color settings are not ported. The end-sky idea maps onto the pack-sky brightness.

## Testing

Enable the module and pick Rain with custom time 18000: your client shows a stormy midnight while other players see the server's sky. Turn the module off: the world's sky returns.
