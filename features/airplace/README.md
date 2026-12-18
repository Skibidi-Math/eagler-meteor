# AirPlace

Places a block where your crosshair is pointing at.

Mirrors Meteor's `AirPlace` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/AirPlace.java).

## What it does

While the crosshair meets no block within the normal interaction range, a longer ray (the
`range` setting behind `custom-range`) looks for the first block past it; a right click then
places against that block's face, into the neighbouring cell when that cell is replaceable.
The overlay draws the target box while the crosshair is in the air, with Meteor's colors.

## Port status: PARTIAL

The ray, the placement and the overlay work through `SelfView.raycast`, `useBlock` and the
world canvas. Meteor intercepts the game's use-item event itself and only acts for block-like
items; the port can't intercept the game's use (docs/meteor/PATCHES.md, P-41 mining control) or
read the held item's kind (P-28 item-use state), so any right click over the air target becomes
a placement attempt and the game's own use runs alongside.

## Testing

On your own server: hold blocks, aim at the sky above ground, right click — the block lands
against the highlighted target. Toggle `render` off and the box disappears. Watch that clicks
over ground still behave normally.
