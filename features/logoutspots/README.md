# Logout Spots

Marks where other players logged out, with a box at their last position.

Mirrors Meteor's `LogoutSpots` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/LogoutSpots.java).

## What works

- The port diffs the players it can see against the ones it saw last tick: a player that goes
  missing leaves a spot at its last known position, a player that comes back clears the spot,
  and leaving the world clears everything, as Meteor does.
- Boxes drawn full height or as a flat square at the feet (Meteor's full-height setting), in one
  color, within a range of the camera. Fixed-size arrays; no allocation in the render loop.

## Known gaps (hooks)

- Meteor keys spots by UUID from the tab list and draws the player's name and health over the
  box; the port keys by name (the facade gives no UUIDs) and draws no label. The name and health
  tag would come with the overlay pass and the entity-view surface (P-47).
- Meteor drops spots on a dimension change; the port keeps them, since the facade hides
  per-player dimensions.

## Testing

On a server with a second account, log that account out; a box should appear where it stood.
Log it back in from the same spot and check the box clears.
