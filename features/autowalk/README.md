# AutoWalk

## What it does

Automatically walks in the chosen direction without you holding a key: the module steers the
physics step's horizontal velocity along **Simple direction** (your current walking speed when
moving, a normal walk pace when idle), so collisions, sneaking and water still behave. It can turn
itself off when you touch a movement key (**Disable on input**) or when your Y level changes
(**Disable on Y change**), and refuses to walk into unloaded chunks.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/AutoWalk.java`
- Simple mode's direction, chunk guard and both disable options; Smart mode is present as a stub.

## Known gaps and how to test

Meteor holds the direction keys down; the framework's movement input has no key setters yet (hook
P-14), so the port steers velocity instead - visible walking is the same but the client-side input
flags aren't. Smart mode needs a pathing engine (Baritone) the port doesn't bundle: choosing it
warns and turns the module off. **Testing:** enable the module in an open area and confirm you
walk forward hands-free; press W - with Disable on input it turns off; walk toward unloaded chunks
and watch it stop at the border.
