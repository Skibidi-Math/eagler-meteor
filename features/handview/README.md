# Hand View

Changes how your hands draw in first person.

Mirrors Meteor's `HandView` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/HandView.java).

## What works

- Per-hand scale and lower through the framework's held-item event: the main hand and off hand
  draw smaller or bigger and sit lower, each with its own setting, with a while-using toggle to
  keep the tweaks off while eating or blocking.

## Known gaps (hooks)

- Meteor moves, rotates and scales each hand in full (vector3d position, rotation and scale per
  hand), follows the rotations manager's server-side angles, poses empty arms, swaps in 1.7's
  poses and changes the swing. The facade's hand event carries scale and a lower offset only
  (P-38's hand pass), so position, rotation, swings and arm poses wait for the hook.

## Testing

Enable the module, hold a sword, and set the main-hand scale to 2: the item should draw bigger
toward the hand. Push the lower setting up and watch it drop down the screen.
