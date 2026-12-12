# Highway Builder

Digs and paves a tunnel along an axis. Status: PARTIAL (marks dig targets and paves; continuous digging needs mining control, P-41).

Mirrors Meteor's `HighwayBuilder` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/HighwayBuilder.java).

## What works

- Picks a direction (north/south/east/west) and walks the tunnel profile ahead of the player: cells at foot and head height that are solid are marked to dig, and a missing floor is paved with the chosen material through `self().useBlock` on the support's face with a PRIORITY_HIGH rotation. The profile and current target draw on the world canvas.

## Gaps

- Meteor hands the work to Baritone, which digs the whole profile with the break sequence and walks; the destroy packets need the mining-control hook (P-41), and the walking stays with the player (no pathing in the browser port). Until the hook lands, dig the marked blocks by hand and the module paves behind you.

## Testing

Face north on a flat plain, enable the module with cobblestone in the hotbar: the profile ahead is outlined and missing floor cells get paved as you walk. With dirt ahead, the dig marks appear per tick.
