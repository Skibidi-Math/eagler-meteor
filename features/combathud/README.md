# Combat HUD

Shows your combat target's name, health and distance. Status: FULL-ish (health bars and enchantments are later steps).

Mirrors Meteor's `CombatHud` (src/main/java/meteordevelopment/meteorclient/systems/hud/elements/CombatHud.java).

## What works

- The target is the living entity under your crosshair within the range setting (a fresh raycast on the module's tick, resolved against the entity list); the line reads "Name 12/20  4m". Rebuilt only when a fact changes, so the draw path allocates nothing; hidden with no target, sample text in the HUD editor.

## Gaps

- Meteor's element draws a health bar and enchantment list; the port's text line carries the same facts, and the enchantment half needs per-entity equipment reads (P-26) plus ping per player.

## Testing

Enable it and aim at a mob: name, hearts and distance appear and follow your crosshair. Look away and it disappears. Drag it in the HUD editor.
