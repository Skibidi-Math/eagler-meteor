# Light Overlay

Shows the blocks mobs can spawn on, drawn as crosses on the ground.

Mirrors Meteor's `LightOverlay` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/LightOverlay.java).

## What works

- A scan of the blocks around the player every scan-interval ticks: a spawn spot is two cells of
  air over a full-cube floor, drawn as the diagonal cross on top of the block, as Meteor draws.
- Two colors, split by the world's clock in place of the light level: red through the night
  hours (spawns now), yellow by day (potential).

## Known gaps (hooks)

- The light level. Meteor asks the world for each spot's block and sky light (its
  `BlockUtils.isValidMobSpawn`) and takes a light-level setting; the facade's blocks carry no
  light (P-33, a light read on the world or block view), so torches, caves and the threshold
  can't be honored — the clock is the only signal, which is right for surface spawns and blind
  to torches.
- The crosses draw through `WorldCanvas.line`, which throws until the adapter implements it
  (P-32, `WorldCanvas.line` in render-webgl2).
- See-through-blocks needs the depth-test choice the canvas doesn't offer.

## Testing

At night on the surface, check crosses mark the dark ground; place torches and note they don't
clear the marks (the known gap), then wait for dawn and check the crosses turn yellow.
