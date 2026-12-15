# Tracers

Draws tracer lines from the camera to the entities you choose.

Mirrors Meteor's `Tracers` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/Tracers.java).

## What works

- A line from the camera to each entity every frame, through the world canvas's `line`, filtered
  by group toggles, a max distance and an invisibility toggle.
- Body / head / feet aim point, an optional stem line through the entity, per-group colors and a
  distance fade.

## Known gaps (hooks)

- Meteor's entity-type list becomes group toggles.
- The offscreen indicator style needs a screen-space pass over projections, the way the overlay
  canvas serves Nametags; lines only for now.
- `WorldCanvas.line` throws until the adapter implements it (P-32, `WorldCanvas.line` in
  render-webgl2); where it hasn't, the module fails loudly rather than drawing nothing, exactly
  as the canvas documents.

## Testing

Join a world, enable Tracers, and check lines reach each mob and player. Toggle the stem and the
aim point, and set a short max distance to see far targets drop out.
