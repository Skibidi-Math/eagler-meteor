# Item Physics

Applies physics to the items lying on the ground.

Mirrors Meteor's `ItemPhysics` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/ItemPhysics.java).

## What works

- The random-rotation setting, as Meteor's.

## Known gaps (hooks)

- The physics needs the item-entity render pass (P-37): Meteor cancels the item entity's flat
  billboard draw and re-renders each item's model standing on its edge, lowered, rotated at
  random and lifted in water, through its item-render and transformation hooks. The facade has
  no item-entity render hook, so items draw flat today and the setting waits for the hook.

## Testing

Drop a stack of items and check the settings screen. The visual check waits for the render hook:
after it lands, items should stand on their edges with their own random turns.
