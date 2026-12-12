# Notifier

Tells you what happened around you. Status: FULL-ish (pearls and others' totems are packet reads).

Mirrors Meteor's `Notifier` (src/main/java/meteordevelopment/meteorclient/systems/modules/misc/Notifier.java).

## What works

- Visual-range joins and leaves: the module diffs the client's players each tick and reports arrivals and departures through `game.showMessage`, with friend filtering and the join/leave text settings.
- Kills through `Events.KILL`, and your own totem pops (the offhand totem vanishing without a swap, the Auto Log way). State resets on world join and leave.

## Gaps

- Pearl tracking and the packet-driven totem pops of other players (the entity-event packet isn't decoded); the notification sounds Meteor plays become plain messages (no sound hook, P-23). The templates are text settings (profile config until text rows render).

## Testing

Enable the module and have a friend walk into and out of visual range: two corner messages. Kill a mob: a kill message. Hold a totem in your offhand and die: a totem-pop message as you respawn.
