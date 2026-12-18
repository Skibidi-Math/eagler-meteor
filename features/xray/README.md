# Xray

Shows the ores you whitelist through the walls.

Mirrors Meteor's `Xray` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/Xray.java).

## What works

- The ghost path: the module hands the world canvas a `BlockGhosts` with Meteor's ore list as
  per-ore toggles (coal, copper, iron, gold, redstone, lapis, diamond, emerald, quartz, nether
  gold, ancient debris), and the canvas meshes them see-through and fully lit within the radius,
  like Meteor's WallHack view.
- Ore ids resolve into game block states once per id; the region re-scans every scan-interval
  ticks and re-meshes only when the ores found actually changed (a checksum).

## Known gaps (hooks)

- Meteor hides every other block by driving the client's section meshes with an opacity and
  forcing ores fully lit (its level-extractor mixin, plus the fluid and ambient-occlusion hooks).
  The facade can't restyle the world's own meshes (P-34, the section-mesher transparency hook),
  so stone stays drawn and the ghosts lie over it: what shows is WallHack, not full Xray.
- Exposed-only and fluid opacity are the same hook.

## Testing

Go mining at depth, enable Xray, and check ore ghosts show through the stone. Turn a toggle off
to see that ore drop out. Watch the cost: the default radius of 24 rescans every 20 ticks.
