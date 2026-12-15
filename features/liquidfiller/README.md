# Liquid Filler

Fills liquid source blocks with the chosen material. Status: FULL-ish (flowing liquid counts as a source).

Mirrors Meteor's `LiquidFiller` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/LiquidFiller.java).

## What works

- Scans the sphere around the player each tick into a reusable bounded list, fills the furthest cells first (Meteor's default sort), selects the material from the hotbar, turns with a PRIORITY_HIGH rotation, and places through `self().useBlock` against the solid support below or beside the cell, up to the per-tick cap. The delay paces batches and a box marks the next cell.

## Gaps

- The fluid state read stops at `isLiquid()`, so flowing liquid counts as a source and gets filled too (harmless in vanilla, one extra block spent); the block whitelist becomes the material choice. Light checks don't apply here.

## Testing

Dig a hole, fill it with water, enable the module with dirt selected: the far cells fill first, one per tick, until the pool is ground. Watch the server accept each placement.
