# Scaffold

## What it does

Automatically places blocks under you: while you walk (or click, with **Only on click**), the
module picks the cell under your feet - one lower while you sneak and don't jump - finds the solid
neighbour to click against, queues your server-side rotations onto that face at high priority, and
places the held block there. **Auto switch** looks through the hotbar for a common scaffold block;
**Fast tower** lifts you by the tower speed whenever you hold jump with headroom, and **Ahead
distance** shifts the placement cell forward along your walk.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/Scaffold.java`
- the underfoot placement, sneak depth, auto-switch, rotations and fast tower through the facade's
useBlock and Rotations.

## Known gaps and how to test

The block whitelist becomes a built-in list of common scaffold blocks (no list settings yet); air
place, radius, multi-block placement and the placement render aren't ported, and the anticheat
story is best-effort - rotations are queued but Meteor's placement order and timing are simplified.
**Testing:** hold cobblestone, enable the module and walk backward off a ledge: a bridge builds
under you; hold jump to tower straight up; right-click mode places one block per click.
