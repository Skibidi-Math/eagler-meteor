# Trail

Leaves a fading trail behind the projectile you fire.

Mirrors Meteor's `Trail` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/Trail.java).

## What works

- Tracking of the nearest projectile that appeared close to you recently (within `acquire-range`,
  and no older than a second, since the entity view carries no owner field): its position goes
  into a fixed ring buffer one point a tick, pausing while it hangs still, as Meteor's
  pause-when-stationary setting does.
- The trail drawn as line segments whose alpha fades with age, so it smokes away behind the
  arrow, pearl or snowball; when the projectile dies or lands, the trail drains from its tail a
  point a tick.
- No allocation in the render loop; the buffer is a fixed array and the segments go through
  `WorldCanvas.line`.

## Known gaps (hooks)

- The path draws through `WorldCanvas.line`, which throws until the adapter implements it (P-32,
  `WorldCanvas.line` in render-webgl2); where it hasn't, the module fails loudly rather than
  drawing nothing.
- Meteor spawns the client's real particles (`mc.level.addParticle`) of the types you pick,
  behind the player, not a projectile; the facade has no particle-spawning call, so the port
  draws a line trail instead and the particle-type list has no equivalent. A spawn-particle hook
  would bring the original back unchanged.
- "Own projectile" is a heuristic (freshly spawned near you): a teammate's arrow fired at your
  side can be taken for yours until the facade's entity view grows an owner read.

## Testing

Fire an arrow or throw an ender pearl; a fading line should follow its flight and drain away
after it lands. Throw a snowball straight up and check the trail pauses while it hangs at the
top (the pause setting).
