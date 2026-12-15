# Freecam

Detaches your view from your body so you can look about freely.

Mirrors Meteor's `Freecam` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/Freecam.java).

## What works

- The view detaches: while on, the port takes the mouse's turns away from the player (the turn
  event) and keeps them for the camera (the camera event), so the camera looks where you steer
  while your body keeps facing where it was.
- The player stands still while on — the move event is cancelled each physics step — the same
  freeze Meteor's freecam applies, and the camera starts from the angles the player looked at.

## Known gaps (hooks)

- The camera never leaves the player's eyes (P-35, a position offset on the camera event).
  Meteor moves the camera through the world on its own position, flying with the keys, through
  walls, and swaps the player out for a fake copy so others see it stand still; the facade's
  camera event carries only the angles, and there is no scroll or key event to fly by, so the
  speed setting waits for the hook.
- Interactions are not blocked: clicking still acts from the player, where Meteor's clicks act
  from the camera.

## Testing

Enable the module and move the mouse: the world should turn while your body stays put. Check
your player no longer walks while on. Flying waits for the camera-position hook.
