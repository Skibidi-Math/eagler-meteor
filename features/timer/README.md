# Timer

Changes the speed of everything in your game. Status: PARTIAL (needs the tick-rate hook, P-13).

Mirrors Meteor's `Timer` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/Timer.java).

## What works

- The multiplier setting (0.1 to 20) and the API the rest of the port uses: `currentMultiplier()` returns the override another module set, else the setting while enabled, else 1; `setOverride(1)` puts the setting back in charge. Meteor's `getMultiplier` semantics.

## Gaps

- Applying it: Meteor's mixin multiplies each tick's delta on the client clock (`MinecraftClientMixin`, today's TickRateManager). The port has no tick-rate hook (P-13), so nothing in game moves faster yet; the adapter reads `currentMultiplier()` the day it lands.

## Testing

Enable the module with multiplier 2: nothing changes until P-13, by design. Unit-test `currentMultiplier()`: with the module off it is 1, on it is the setting, and an override wins over both.
