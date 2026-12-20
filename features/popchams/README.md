# Pop Chams

Draws a ghost where a player popped a totem.

Mirrors Meteor's `PopChams` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/PopChams.java).

## What works

- Pop detection from what the facade serves: a player whose health collapses to almost nothing
  and comes back within a few ticks, without having died, pops. Each pop leaves a ghost in a
  fixed list (one ghost per player when `only-one` is on).
- Ghosts drawn as boxes that rise (`y-modifier`) and shrink (`scale-modifier`) over the render
  time and fade out, dropping when the time is up.

## Known gaps (hooks)

- Meteor renders the player's whole model as a wireframe ghost through its fake-player renderer
  and keys ghosts by UUID from the raw entity-event packet (the totem event, entity 35). The
  facade can't read the packet's payload (P-42) and the canvas takes whole block corners, so the
  detection is a heuristic and the ghost is a box: a respawn after death can leave a ghost, and
  a totem held at low health can miss one.

## Testing

On a server, have another player pop a totem near you; a white ghost should rise and fade from
where they stood. Lower the render time and check ghosts drop sooner.
