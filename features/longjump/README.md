# LongJump

## What it does

Allows you to jump further than normal. **Vanilla** mode waits for the jump's sprint-boost tick
(the step whose vertical velocity is the engine's 0.3332 jump value) and replaces the horizontal
motion with a flat boost in your movement direction. **Burst** mode builds up a run: the first step
multiplies your speed, the jump lifts you to the classic 0.42, and the following steps decay the
speed back toward the walking pace, then it turns itself off after the jump. A server teleport (a
rubberband) turns the module off when **Disable on rubberband** is on.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/LongJump.java`
- both shipped modes' staged speeds (Vanilla's 1.261 boost factor, Burst's 6x runup, 2.149 boost
and decay), the only-on-ground and on-jump gates and the auto-disable.

## Known gaps and how to test

Glide mode's per-tick motion tables ride on engine internals the facade doesn't mirror, so it isn't
shipped. The timer setting needs the tick-rate hook (P-13). Speed-effect multipliers and the
engine's collision nudges are folded into flat paces, and strafing during the boost follows your
keys rather than Meteor's exact input algebra. **Testing:** sprint with Burst on and watch the
runup-boost-decay arc, landing several blocks further than a normal sprint jump; leave Auto disable
on and confirm the module turns itself off after the jump.
