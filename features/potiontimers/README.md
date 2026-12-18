# Potion Timers

Lists your status effects with the time left on each. Status: FULL.

Mirrors Meteor's `PotionTimersHud` (src/main/java/meteordevelopment/meteorclient/systems/hud/elements/PotionTimersHud.java).

## What works

- Reads the effects from the framework's player view each tick (name, level as a roman numeral when the amplifier toggle is on, clock showing time left in m:ss); infinite effects show a dash, harmful effects take the theme's warning tone. The lines rebuild on the tick into a bounded buffer; the draw path allocates nothing. Sample effect list in the HUD editor.

## Gaps

- Meteor draws each effect's own icon with the timer; the port's lines are text only - the effect icons arrive when the framework's effect draw is exposed to custom elements.

## Testing

Drink a speed potion and enable the element: the effect appears with its clock counting down, disappearing when it runs out. Milk yourself and the list empties. In the HUD editor a sample list shows placement.
