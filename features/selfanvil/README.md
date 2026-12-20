# SelfAnvil

Automatically places an anvil on you to prevent other players from going into your hole.

Mirrors Meteor's `SelfAnvil`
(`src/main/java/meteordevelopment/meteorclient/systems/modules/combat/SelfAnvil.java`).

## Port status

- Each tick it looks two blocks above your feet: replaceable, it clicks an anvil from your hotbar
  (all three anvil states count) against the nearest solid neighbour, with the rotation queued
  server-side, and switches itself off the tick the anvil lands. If an anvil is already in the
  cell, the module switches off with nothing placed.

Gaps: Meteor clicks the anvil straight into the cell without a support block (its BlockUtils
places via the packet path); the port needs a solid neighbour to click against — the same
packet-place hook as SelfWeb and AntiAnvil (docs/meteor/PATCHES.md, P-26). Meteor also cancels
the anvil screen when it opens; the framework has no screen-open event yet (the screen accessors
of P-27 don't fire one), so the anvil UI still shows if you click through the placed anvil.

## Testing

On your own server: stand in a 1-block-deep hole with an anvil on your hotbar, enable the module —
the anvil appears two blocks above your feet and lands on your head; the module toggles itself
off. In flat open ground with nothing solid adjacent to the cell, it waits (that is the P-26 gap).
