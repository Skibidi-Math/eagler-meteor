# Trident Boost

## What it does

Boosts you when using riptide with a trident: in water, the module watches for the riptide launch -
the step where your velocity suddenly multiplies while a trident is in hand - and scales that
velocity by the boost setting, so riptide III throws you harder. With **Out of water** on,
right-clicking a trident in dry air gives you the launch velocity anyway, straight along your look
direction.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/TridentBoost.java`
- the multiplier (Meteor's 2 default) applied at the launch and the allow-out-of-water option.

## Known gaps and how to test

Meteor multiplies the riptide at the engine's velocity event with the real riptide flag; the port
detects the launch by its velocity spike (P-17 for the flag), so an oddly strong knockback while
holding a trident can read as a launch once per cooldown window. The out-of-water launch is a
velocity gift, since vanilla riptide refuses to fire dry - the client-side spin and sound aren't
reproduced. **Testing:** stand in rain or water with a riptide trident, channel and release: you
fly noticeably further with Boost 2; on dry land, right-click with Out of water on and you launch
anyway.
