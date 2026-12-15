# Entity Owner

Shows who owns the tameable you look at.

Mirrors Meteor's `EntityOwner` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/EntityOwner.java).

## What works

- A stand-in marker: every frame the port draws a small box over the tameable families (wolves,
  cats, parrots, horses, donkeys, mules, llamas, camels, foxes) within range, at the spot the
  owner's name would hang, in the color settings chosen.

## Known gaps (hooks)

- The owner name. Meteor reads the owner reference off tameable animals and ender pearls
  (its `TameableEntity` owner mixin), resolves it through the tab list, and falls back to
  Mojang's session server for offline owners. The facade's entity view has no owner field or
  UUID, so the name cannot be drawn; the marker tells you where to look, not who owns it.

## Testing

Tame a wolf and enable the module: the wolf should carry a small marker above its head. The
name check waits for the owner hook.
