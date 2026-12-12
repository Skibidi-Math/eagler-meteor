# Flight

## What it does

Lets you fly: the Velocity behaviour drives every physics step from the movement keys - hover (no
vertical velocity), rise with the jump key, sink with sneak, and a flat horizontal speed in the
direction you hold, with sprinting multiplying it the way Meteor's fly-speed formula does (speed x
10, or x 15 sprinting). **Vertical speed match** uses the same multiplier up and down; **No sneak**
stops the sneak key from reaching the game so you can't sink by accident.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/Flight.java`
- Velocity mode's hover, rise, sink, directional speed and sprint factor through the MOVE event,
plus the no-sneak input clearing.

## Known gaps and how to test

Meteor's Abilities mode flips the player's fly ability flags, which the facade can't touch (P-17):
choosing Abilities runs the Velocity behaviour instead - the flight works, the mechanism differs.
The anti-kick group (scheduled dips below the float threshold, or rewriting Y in the move packets)
needs packet construction (P-09); its settings are kept and inert, so on strict servers expect the
usual fly kick while airborne long - pair with NoFall. **Testing:** enable Flight in an open area:
you hover. Hold jump to rise, sneak to sink, W to fly forward; sprint and confirm the extra pace.
