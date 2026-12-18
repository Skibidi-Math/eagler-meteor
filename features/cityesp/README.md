# City ESP

Marks the block to break to city the nearest player: the blast-proof block beside their feet.

Mirrors Meteor's `CityESP` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/CityESP.java).

## What works

- Once a tick the port finds the nearest player within range plus two (Meteor's interaction
  range), checks the four blocks beside their feet for obsidian, crying obsidian, netherite
  block, respawn anchor or ancient debris, and picks the nearest to you.
- The block draws as a box while it and the target last; nothing draws without a target.

## Known gaps (hooks)

- Meteor's sort-priority choice (nearest versus lowest health) is folded into nearest-first,
  since the port's entity lists are already ordered that way.

## Testing

Stand next to another player who is parked in a hole floored with obsidian; the obsidian beside
them should highlight. Break it and check the highlight moves or drops.
