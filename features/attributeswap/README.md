# Attribute Swap

Swaps to another hotbar slot the moment you attack.

Mirrors Meteor's `AttributeSwap` (src/main/java/meteordevelopment/meteorclient/systems/modules/combat/AttributeSwap.java).

## Port status

Works: on the framework's attack event it swaps to the target slot (Simple) and returns after the swap-back delay; Smart mode adds the shield breaker: when the entity under your crosshair holds a shield, it swaps to an axe first; only-on-weapon gates the swap by held item id.
Gaps: whether a target is actively blocking, their effects, attributes and fall state are not exposed (P-30 territory), so only the shield-breaker check is ported; swap-on-miss needs a miss event the framework does not fire (P-34); the per-weapon-family toggles are folded into one.

## Testing

Enable Attribute Swap with a target slot, hit something: your hotbar should flash to the target slot and back after the delay.
