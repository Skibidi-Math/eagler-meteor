# ClickTP

## What it does

Teleports you to the block you click on: a right click while the module is on raycasts up to two
hundred blocks from your eyes, works out the landing position on top of the hit block's face
(middle of the block, stepped out along the clicked face), and plans the classic ranged-teleport
packet burst that keeps the server's distance check quiet.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/ClickTP.java`
- the ray, the landing math and the packet plan (ceil(distance / 10) - 1 on-ground packets then one
Pos packet) are Meteor's; the send side waits on the hook.

## Known gaps and how to test

The teleport packets can't be constructed through the facade yet (hook P-09, packet construction):
the port does the click, the ray and the math, then reports once that the send is missing and stays
put. Meteor's guards (skip when the crosshair is on an entity or when you hold a block item) also
aren't portable. **Testing:** enable the module and right-click a distant block face - you should
get the missing-hook message (until P-09 lands) and no movement; on a server with P-09 wired, the
same click should drop you on that block.
