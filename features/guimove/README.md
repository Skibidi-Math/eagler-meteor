# GUI Move

## What it does

Lets you keep walking while a screen is open: when you open an inventory (or any other screen), the
port replays the movement keys you had held when it opened - the walk direction carries on at the
pace you were going, and with the **Jump**, **Sneak** and **Sprint** options on, those keys keep
acting too (the hop re-fires on the ground; sneak and sprint flow into the game's own input). When
the screen closes, your real keys take over again.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/GUIMove.java`
- the three options and the move-while-open behaviour; live keys still override the snapshot when
the game passes them through.

## Known gaps and how to test

Meteor passes your live key presses through while the screen is open; the framework has no key
setters or key events yet (P-14), so the port replays the snapshot from screen-open - start moving,
then open the screen. Note Incari may also block keys on screens entirely; if nothing reaches the
movement event with a screen open, that's the adapter, not the module. Screens with a text field
(chat, signs, anvils) can't be told apart from containers by name yet, so they replay too; arrow-key
rotation needs both P-14 and a turn channel for it. **Testing:** walk forward, open your inventory:
you keep walking. Close it and steer again; toggle the Sneak option and confirm crouch carries on.
