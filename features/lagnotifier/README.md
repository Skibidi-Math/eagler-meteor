# Lag Notifier

Tells you when the server has gone quiet. Status: FULL-ish (packet-stream watch instead of tick-rate reads).

Mirrors Meteor's `LagNotifierHud` (src/main/java/meteordevelopment/meteorclient/systems/hud/elements/LagNotifierHud.java).

## What works

- While you're in a world, any stretch without a received packet past the threshold (default 1000 ms) means the connection is starving: the element shows "Lagging (Ns)" at the top center in the theme's warning tone. The first packet back resets it, and joining a world resets the clock. The text is rebuilt only when the shown second changes.

## Gaps

- Meteor reads the server's tick-rate counter from the keep-alives; the port watches the packet stream instead, so a server sending sparse-but-live packets (no movement) could read as lagging at very low thresholds.

## Testing

Join your own server, then suspend it (or unplug briefly): within the threshold the banner appears and counts up; the moment a packet arrives it vanishes. Set the threshold low and idle in an empty world to see it trigger on quiet-but-live servers.
