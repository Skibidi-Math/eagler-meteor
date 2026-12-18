# EXP Thrower

Automatically throws XP bottles from your hotbar.

Mirrors Meteor's `EXPThrower` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/EXPThrower.java).

## What it does

While the module is on, a bottle from the hotbar is thrown straight down every tick: the port
queues a rotation with the player's yaw and a pitch of 90 through the server-side rotation
queue, selects the bottle's slot with `InvUtils.selectItem`, uses it, and puts the old slot
back with `InvUtils.restore` — Meteor's sequence with its swap-back. Meant for mending setups,
where the bottles repair what you hold.

## Port status: FULL

Nothing is missing from the facade here: rotations, slot selection and the use action are all
available, so the module is a straight port of Meteor's tick handler.

## Testing

On your own server: hold a mending tool, fill the hotbar with XP bottles and enable the module —
bottles rain straight down at your feet and the tool's durability climbs. Confirm your selected
slot comes back after each throw.
