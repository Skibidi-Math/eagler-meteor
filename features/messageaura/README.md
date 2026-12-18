# Message Aura

Messages every player that enters render distance. Status: FULL.

Mirrors Meteor's `MessageAura` (src/main/java/meteordevelopment/meteorclient/systems/modules/misc/MessageAura.java).

## What works

- Each tick the module diffs the known player ids against the entities the client holds (the game's own list already excludes you) and greets arrivals through `game.sendChat("/msg <name> <message>")`. The seen set clears on disable, so rejoining re-greets, and the ignore-friends toggle reads the port's friend system.

## Gaps

- The greeting lands on the next tick after arrival rather than the arrival instant (no per-entity event in the port); the message is a text setting (profile config until text rows render).

## Testing

Stand in a busy spot with the module on and a friend walks in: they should receive your message exactly once. Have them leave and return: one more message. Friends (if set) get nothing.
