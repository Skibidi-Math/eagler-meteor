# Self Web

Webs your own feet cell so you slow to a crawl.

Mirrors Meteor's `SelfWeb` (src/main/java/meteordevelopment/meteorclient/systems/modules/combat/SelfWeb.java).

## Port status

Works: places a cobweb into your feet cell (and above with double-place) clicked against a solid neighbour, Normal or Smart mode (Smart waits for a player inside the range), auto-toggle after the web lands, server-side rotations.
Gaps: Meteor clicks the web into your own hitbox without a support block; that needs the packet-place hook (P-26), so a cell with no adjacent solid block stays unwebbed. No render.

## Testing

Enable SelfWeb on flat ground: a cobweb should appear under you and the module should toggle off.
