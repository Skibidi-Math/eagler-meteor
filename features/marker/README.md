# Marker

Renders shapes for large scale projects, Meteor's Marker.

Mirrors Meteor's `Marker`
(src/main/java/meteordevelopment/meteorclient/systems/modules/render/Marker.java).

## Port status

- Renders the enabled shapes as world-space boxes with the module's colour and distance
  settings the facade supports.
- Known gaps: Marker's full schematic-format loaders need the render hooks
  (docs/meteor/PATCHES.md); distance-based fading follows the port's render pattern.

## Testing

On your own server: enable the module in a world with marked structures and check the shapes
draw at range.
