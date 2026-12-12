# Camera Tweaks

Controls your third-person camera.

Mirrors Meteor's `CameraTweaks` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/CameraTweaks.java).

## What works

- The smooth-camera toggle: while on, the view glides like the game's cinematic camera, through
  the framework's smooth-camera override, and the game's own comes back when the module turns
  off.

## Known gaps (hooks)

- The module's substance needs the camera itself (P-40): Meteor moves the third-person camera
  farther out than the game allows, lets it clip through blocks instead of pulling in, and
  scrolls the distance with the mouse. The facade places the camera itself and exposes no
  distance, no clip flag and no scroll event, so the clip, camera-distance and scroll settings
  are kept for the hook and change nothing today.

## Testing

Enable the module with smooth camera on and turn your view: it should glide. The distance and
clip checks wait for the camera-position hook.
