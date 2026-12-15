# AutoClicker

Automatically clicks.

Mirrors Meteor's `AutoClicker` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/AutoClicker.java).

## What it does

Press mode waits the set tick delay between clicks, then acts; Hold mode acts every tick, which
lands about the same clicks a second as holding the button. The left button attacks whatever
entity the crosshair holds (the game's own attack, cooldown included); the right button uses the
held item in air. The `while-in-screens` setting decides whether any of this runs while a
screen is open.

## Port status: PARTIAL

Meteor presses the game's mouse keys themselves, which also swings at blocks and uses items on
blocks. The port can't inject mouse input yet (docs/meteor/PATCHES.md, P-17 input injection),
so left clicks only reach the crosshair's entity and right clicks only use the item in air —
timer-driven `self.attack(id)` and `self.useItem()` in place of real key presses.

## Testing

On your own server: aim at a mob and enable Press mode with a delay of 2 — it dies at a steady
rate. Hold bread and switch the right mode on: you eat without pressing anything. Open a chest
with `while-in-screens` off and confirm nothing clicks inside it.
