# Speed Mine

Allows you to quickly mine blocks.

Mirrors Meteor's `SpeedMine` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/SpeedMine.java).

## What it does

Meteor's Damage mode tops the client's break progress up once it passes 0.7, so the block
finishes the moment the server's timing allows; Normal mode raises the mining speed multiplier;
Haste mode applies a hidden haste effect; the Grim bypass adds an abort packet above the block
to slip past Grim's fastbreak check. The module ships all four modes' settings, the block list
the module works for, and the queries (`modifier()`, `hasteAmplifier()`, `grimBypass()`,
`instamine()`, `filter()`) the adapter will apply once the hooks land.

## Port status: PARTIAL (guarded no-op)

All four write into the client's mining internals, which the facade can't reach yet — mining
control (docs/meteor/PATCHES.md, P-41), status effect access for Haste (P-43), packet fields for
the Grim bypass (P-42) — so nothing applies in game. The settings keep their values and the
queries are unit-testable.

## Testing

Nothing changes in game until the hooks land, by design. Unit-test `filter` (empty list matches
everything, listed ids match exactly) and the mode-gated getters (modifier 1 and haste 0 while
the module is off).
