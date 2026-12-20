# WallHack

Makes blocks translucent.

Mirrors Meteor's `WallHack`
(`src/main/java/meteordevelopment/meteorclient/systems/modules/render/WallHack.java`).

## Port status

- The chosen occluders — stone, deepslate (with its cobble), dirt, grass block, sand, gravel,
  netherrack, end stone — draw as see-through ghosts at the chosen opacity, over a radius around
  you. Nothing shows until you switch a block on or raise the opacity, exactly Meteor's empty
  block list and opacity of zero. Toggling the module, crossing a section border, or changing the
  radius re-meshes what the canvas holds.

Gaps: Meteor gives the client's own section meshes the opacity (its level-extractor mixin), so
its ghosts cover the whole render distance and the real blocks stay hidden behind them; the
facade can't restyle the world's meshes (docs/meteor/PATCHES.md, P-34), so the port draws ghosts
over a radius and the solid blocks stay drawn underneath. The occlude-chunks toggle rides the
same meshes and waits on that hook too.

## Testing

On your own server: enable the module, raise Opacity to 200 and switch Stone on — stone walls
around you draw see-through; dig into deepslate with Deepslate off and it stays solid-looking.
Toggle the module off and the ghosts disappear at once.
