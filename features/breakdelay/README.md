# BreakDelay

Changes the delay between breaking blocks.

Mirrors Meteor's `BreakDelay` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/BreakDelay.java).

## What it does

After a mining tick goes through, the following block-break events are cancelled for the
`cooldown` ticks, so the next block only starts breaking once the delay has passed. With
`no-insta-break` the first break after a left click is let through and the ones after it wait
the vanilla five ticks, so an instant-break block isn't misbroken by the click that meant to
reach it.

## Port status: PARTIAL

Meteor writes the game's own block-break cooldown through its block-breaking-cooldown event,
which pauses the client's destroy progress cleanly between whole blocks. The port cancels mining
ticks through the block-break event instead (docs/meteor/PATCHES.md, P-41 mining control is
missing), which spaces the same breaks out but counts the delay from every mining tick rather
than from a finished block.

## Testing

On your own server: set cooldown 5 and drag the crosshair across a wall of stone — breaks come
at a steady metronome instead of back-to-back. Enable no-insta-break, aim through a torch line
at instant-break blocks, and confirm the first click after each re-aim doesn't misbreak.
