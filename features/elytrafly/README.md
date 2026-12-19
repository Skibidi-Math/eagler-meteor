# ElytraFly

Gives you more control over your elytra.

Mirrors Meteor's `ElytraFly` (src/main/java/meteordevelopment/meteorclient/systems/modules/movement/elytrafly/ElytraFly.java)
and its mode classes.

## Port status

- Vanilla mode drives the flight through the port's move event: the fall multiplier tames the
  descent, the horizontal and vertical speeds follow the movement keys (with the acceleration ramp
  and its start/step settings), stop-in-water, no-unloaded-chunks, no-crash look-ahead and
  auto-hover near the ground all behave as Meteor's.
- Pitch40 mode pitches you between the bounds at the configured rotation speeds so the elytra's
  own physics ride the descent and the climb, exactly Meteor's cycle.
- The inventory group works: a broken elytra is replaced at the durability threshold, fireworks
  are replenished into the chosen hotbar slot, and chest-swap equips or puts away the elytra
  (Always swaps on toggle, Wait for ground swaps back on landing).
- Autopilot steers forward above the minimum height and, with use-fireworks, spends a rocket from
  the hotbar every `firework-delay` seconds.

## Known gaps

- Meteor's Packet and Bounce modes are not ported: Packet needs move-packet construction
  (docs/meteor/PATCHES.md, P-09) and Bounce needs key setters and the elytra-start command packet
  (P-14, P-09) - their settings are left out with them.
- Auto-take-off jumps for you but can't send the start-flying command packet, so the double-jump
  deploy stays yours (no listed hook covers command packets; see AutoWasp's note).
- Gliding is inferred from an elytra on the chest while airborne - the facade has no gliding flag
  (P-17).
- `insta-drop` needs the on-ground status packet (P-09) and is kept for Meteor-compatible
  profiles until then.
- The chest-swap swap goes through the slot swap the ChestSwap module uses, not Meteor's module
  call (the port's modules can't reach each other).

## Testing

On your own server: put on an elytra, jump off something and enable the module; check the fall
multiplier against a free fall, steer with the keys, and let autopilot fly you forward with
fireworks. Switch to Pitch40 between two altitudes and watch the pitch cycle.
