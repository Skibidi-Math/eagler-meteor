# Spam

Sends the same message over and over. Status: FULL.

Mirrors Meteor's `Spam` (src/main/java/meteordevelopment/meteorclient/systems/modules/misc/Spam.java).

## What works

- Sends the configured message through `game.sendChat` on a timer (the delay setting in ticks, plus jitter between the delay bounds when enabled), continuously while enabled; the text is a text setting (profile config until text rows render).

## Gaps

- Meteor's extras (a suffix counter with start/end, swapping between multiple messages) are folded into the single text + delay + jitter model; a true message list needs list settings the port doesn't have yet.

## Testing

Set a message and a 20-tick delay, enable on your own server: the same line arrives in chat once per second until you disable. Try two delay values to feel the jitter.
