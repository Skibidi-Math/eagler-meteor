# AutoRespawn

Automatically respawns after death.

Mirrors Meteor's `AutoRespawn` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/AutoRespawn.java).

## What it does

Once a tick, while the module is on, a dead player leaves the death screen after the configured
`delay` ticks: the port calls the facade's respawn, so the death screen never shows unless the
module is off or the delay is long enough to catch it. A delay of 0 is Meteor's instant respawn.

## Port status: FULL

The death read and the respawn action are both on the facade, so the module works end to end.
The only gap: Meteor also records a death waypoint at the spot, and the port's waypoint system
isn't writable from modules yet.

## Testing

On your own server: die (fall into the void with a totem-less setup) and confirm you come back
without touching the death screen; set the delay to 40 and confirm the screen shows for two
seconds first.
