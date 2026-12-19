# Speed

Modifies your movement speed when moving on the ground.

Mirrors Meteor's `Speed` (src/main/java/meteordevelopment/meteorclient/systems/modules/movement/speed/Speed.java)
and its mode classes (`modes/Vanilla.java`, `modes/Strafe.java`).

## Port status

- Vanilla mode drives the step's velocity toward the held movement keys at the configured
  blocks-per-second, with the Speed effect's boost folded in, exactly as Meteor's Vanilla mode
  computes it.
- Strafe mode runs Meteor's staged jump-and-gain cycle (reset, hop, slowdown, decay) through the
  port's move event, with the speed-limit cap and the rubberband reset on the position packet.
- Meteor's settings `mode`, `vanilla-speed`, `strafe-speed`, `speed-limit`, `in-liquids`,
  `when-sneaking` and `only-on-ground` are all there; the `timer` override is kept for
  Meteor-compatible profiles but needs the tick-rate hook to act.

## Known gaps

- The Speed and Slowness effect reads go by the effect's display name until the effect-id hook
  (docs/meteor/PATCHES.md, P-43), so a client language without the English names loses the boost.
- Riding a vehicle can't be detected (P-15), so the module keeps steering while mounted.
- Strafe's collision reset approximates Meteor's box-collision probe with the on-ground flag, so
  the stage cycle restarts on landing rather than on the predicted collision.
- The `timer` setting does nothing until the client tick-rate hook (P-13) lands.
- Gliding is inferred from an elytra on the chest while airborne - the facade has no gliding flag
  (P-17).

## Testing

On your own server: enable the module, walk forward and watch the pace change with
`vanilla-speed`; jump repeatedly with Strafe mode to feel the gain cycle. Turn `speed-limit` on
against a Grim server to check the cap.
