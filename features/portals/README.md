# Portals

Allows you to use GUIs normally while in a Nether Portal.

Mirrors Meteor's `Portals` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/Portals.java).

## What it does

Vanilla closes the game's screens the moment you stand in a portal. Meteor keeps them open by
stopping the client's portal screen handling while a screen is up. The module carries the
`keep-screens` setting and the query `Portals.keepScreens()` the adapter will apply once the
hook lands.

## Port status: PARTIAL (guarded no-op)

The facade has no say in the game's portal input handling yet (portal screen handling,
docs/meteor/PATCHES.md, P-45), so screens still close in portals. The query is live: true while
the module is on and the setting is on, false otherwise.

## Testing

Nothing changes in game until P-45 lands, by design. Unit-test `keepScreens` against the module
and setting states, and confirm the module never touches packets or screens on its own.
