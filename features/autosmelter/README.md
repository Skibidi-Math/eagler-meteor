# Auto Smelter

Refuels furnaces, feeds them smeltables and collects results. Status: PARTIAL (needs container screen hook P-27).

Mirrors Meteor's `AutoSmelter` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/AutoSmelter.java).

## What works

- Detects furnace, blast furnace and smoker screens, reports the gap once with the profile's fuel choice and toggles, and resets when the screen closes. Nothing throws.

## Gaps

- The loop itself: Meteor reads `AbstractFurnaceMenu`'s slots and drives fuel, smeltables and results through container clicks. The facade moves slots only in the player's own inventory until the container screen hook (P-27) lands; the fuel choice and the disable-when-out-of-items and auto-close toggles drive the loop then.

## Testing

Open a furnace with the module on: a one-time notice appears with the configured fuel. After P-27, load ore and fuel into your inventory and the furnace should keep itself fed.
