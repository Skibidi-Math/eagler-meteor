# Auto Web

Webs another player to stop them moving.

Mirrors Meteor's `AutoWeb` (src/main/java/meteordevelopment/meteorclient/systems/modules/combat/AutoWeb.java).

## Port status

Works: nearest-player targeting with movement prediction, cobweb placement into the target's feet cell (and above with doubles), place-range and walls-range checks via raycast, hotbar web switch, server-side rotations.
Gaps: no render, nearest-only target priority, and webs with no adjacent solid block need the packet-place hook (P-26).

## Testing

Have another player walk past, enable Auto Web with cobwebs: webs should land in their cell and the cell above when doubles is on.
