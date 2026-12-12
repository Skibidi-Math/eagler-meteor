# Crystal Aura

Places and detonates end crystals on the position that hurts the target most.

Mirrors Meteor's `CrystalAura` (src/main/java/meteordevelopment/meteorclient/systems/modules/combat/CrystalAura.java).

## Port status

Works: break side attacks the nearest end crystal in range when the blast clears the minimum damage and the self-damage cap (face place relaxes the floor to 1.5 for boxed-in targets); place side scans the cells around the target for obsidian or bedrock support (or support-mode obsidian placed first), ranks crystal positions with DamageUtils.explosionDamage at CRYSTAL_POWER, skips cells intersecting entities, and places via useBlock with the crystal item selected and combat-priority rotations; place and break delays.
Gaps: damage is raw (armor and blast protection need the entity armor read, P-25), the offhand crystal slot is unused (hotbar selection only), there is no packet-place ordering, yaw-step rotations, 1.12 placement, pause groups or render, and anticheat timing is plain delays.

## Testing

On a 1.21+ server with another player nearby: place a couple of obsidian around them and enable Crystal Aura with end crystals in your hotbar; it should place on the best cell and break the crystal. Check the log for missed placements.
