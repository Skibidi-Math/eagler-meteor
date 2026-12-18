# Break Indicators

Shows how far along the block you are breaking is.

Mirrors Meteor's `BreakIndicators` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/BreakIndicators.java).

## What works

- The block-break event fires every mining tick with the block and its progress; the module
  keeps the blocks still being mined in a small ring, drops a block whose progress stops
  refreshing for `forget-after` ticks, and draws each as a box whose fill's alpha follows the
  progress, in a color slid from the start color to the end color.

## Known gaps (hooks)

- Meteor shrinks the box to the block's collision shape as the break goes on and reads other
  players' destruction from the client world's map. The facade only reports the player's own
  break and the canvas takes whole block corners, so the port shrinks with alpha instead of
  geometry.
- The packet-mine and highway-builder integrations don't exist here (those modules aren't ported
  yet).

## Testing

Start breaking a stone block and watch the fill slide from green toward red as the progress
grows. Stop half way and check the box fades out after the forget time.
