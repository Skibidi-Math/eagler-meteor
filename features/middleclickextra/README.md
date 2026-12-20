# Middle Click Extra

Perform various actions when you middle click.

Mirrors Meteor's `MiddleClickExtra` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/MiddleClickExtra.java).

## What it does

A middle click with no screen open picks the mode's item out of the hotbar, selects it, and uses
it: the immediate modes (Pearl, XP, Rocket, Wind charge) use once and swap back when the setting
says; the holding modes (Bow, Gap, EGap, Chorus) keep using until the item is spent or the hold
ticks out. AddFriend turns the player under the crosshair into a friend (or removes them), with
the optional `%player` greeting message.

## Port status: PARTIAL

Gaps against Meteor 1:1: Meteor holds the use key down and watches the item-use events to stop
at the bow's full power — the port times the hold instead (item-use state, docs/meteor/PATCHES.md,
P-28). Quick swap's single-packet inventory trick needs packet fields (P-42), so the setting
stands by and the module swaps the plain way. The middle click itself depends on the framework's
click event carrying button two (input, P-17).

## Testing

On your own server: set mode Pearl, aim at the sky and middle click — the pearl flies and the
old slot returns with swap-back on. Set mode Bow, middle click and hold nothing: the shot still
fires at the timed hold. Middle click a player in AddFriend mode and check `.friends list`.
