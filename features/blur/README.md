# Blur

Blurs the world behind your open screens.

Mirrors Meteor's `Blur` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/Blur.java).

## What works

- Settings that mirror Meteor's: the 1 to 20 strength levels, the fade time, and which screens
  take it (inventories, chat, other), so profiles stay close to Meteor's.

## Known gaps (hooks)

- The blur itself needs a screen-backdrop pass (Meteor's blur pipeline over the
  `GuiGraphics` fill the screen mixins draw behind open screens): Meteor takes the frame after
  the world renders, runs its own blur pipeline over it and draws it behind the open screen. The
  facade has no post-process hook for screens — no frame to read, no shader to run — and the
  framework's motion blur is a different effect over the world, not a backdrop, so the module
  changes nothing today.

## Testing

Enable the module and open your inventory. The blur check waits for the backdrop hook: after it
lands, the world behind the screen should smear by the strength you set.
