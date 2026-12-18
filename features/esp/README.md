# ESP

Draws boxes around the entities you choose, through walls.

Mirrors Meteor's `ESP` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/ESP.java).

## What works

- Box drawing every frame over the world canvas, filtered by group toggles (players, animals,
  monsters, other living things) and a range setting.
- Per-group colors with alpha, a shape mode (both / lines / fill), fill opacity, and a
  fade-distance that dims the color near the camera, like Meteor's.
- Dead entities, armor stands and the player's own body are skipped.

## Known gaps (hooks)

- Meteor's entity-type list becomes group toggles.
- Shader, glow and 2D modes need the render pipeline (P-38); the port draws boxes only.
- The canvas takes whole block corners, so boxes round outward to block edges instead of the
  entity's exact bounding box.

## Testing

Join any world, enable ESP in the Visual menu, spawn mobs and other players, and check the boxes
follow them through walls. Lower the fade distance and walk up to an entity to see it dim.
