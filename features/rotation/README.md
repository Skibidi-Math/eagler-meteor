# Rotation

Changes and locks your yaw and pitch.

Mirrors Meteor's `Rotation` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/Rotation.java).

## What it does

Simple mode holds the set angle every tick, both axes independently; Smart mode snaps to the
compass points and the pitch steps (45 degrees around, 30 up and down) while leaving small
movements alone, exactly Meteor's rounding; None on an axis leaves it alone. Two ways to apply
the lock: with `hold` off the player's own view is set (Meteor's client-side lock); with `hold`
on the angle goes through the port's server-side rotation queue every tick instead, at the
`priority` you pick, so other modules' rotations win or lose by that priority and your view
stays free.

## Port status: FULL-ish

Both lock modes, both apply paths and the priority work. The hold path shares the rotation queue
with every other ported module — while it holds, a higher-priority module's rotation (combat
aiming) wins, which is the queue's contract, not a gap.

## Testing

On your own server: enable with yaw Simple at 180 and confirm your view snaps south and stays.
Switch to Smart and nudge the view — it steps back to the nearest 45 degrees. Turn hold on and
confirm the view stays yours while the server sees the locked angle in your movement packets.
