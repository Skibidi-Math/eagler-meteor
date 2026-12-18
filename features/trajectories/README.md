# Trajectories

Predicts the flight of the projectile you hold and where it lands.

Mirrors Meteor's `Trajectories` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/Trajectories.java).

## What works

- The arc from the eyes along the view for the held projectile: snowballs, eggs, ender pearls,
  experience bottles, splash and lingering potions and wind charges (the thrown family), and
  arrows, bows, crossbows and tridents (the weapon family), each toggleable.
- Simple integration at the task's constants: launch speed 3.0 a tick, gravity 0.05, drag 0.99,
  for `simulation-steps` ticks, a line per step through the canvas, stopping at the first solid
  block with a box on the landing block.

## Known gaps (hooks)

- The path draws through `WorldCanvas.line`, which throws until the adapter implements it (P-32,
  `WorldCanvas.line` in render-webgl2); where it hasn't, the module fails loudly rather than
  drawing nothing.
- Meteor's simulator is per-item: trident and bow speeds follow the item and its charge,
  crossbows with multishot draw three paths, and the path stops at entities too. The port
  simulates the one held item at a flat speed and stops at blocks only.
- The landing box is a whole block, not Meteor's quarter-block hit quad, because the canvas
  takes block corners.

## Testing

Hold a snowball or a bow, look across terrain, and check the arc bends down to the landing box.
Charge the bow differently and note the arc doesn't change (the known gap).
