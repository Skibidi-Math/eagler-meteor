# Blink

## What it does

Lets you teleport while suspending your motion updates: while the module is on, every outgoing
player-move packet is cancelled and remembered - the server sees you stand still while you keep
moving locally. When it turns off (or the **Pulse delay** elapses), the held packets go out in
order and you snap to where you actually walked. On disable it reports how many packets were held
and for how long; on world leave the buffer is dropped.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/Blink.java`
- the cancel-and-queue on move packets, the pulse delay and the release ordering.

## Known gaps and how to test

This module is **partial** by design: the hold-and-release half needs the adapter to re-send the
raw packet objects it handed the module (hook P-12, the adapter-side packet buffer). The port
cancels and queues reliably and releases through the facade's packet send, which works once the
adapter accepts held packets and costs nothing where it doesn't. Meteor's fake-player model at the
start position needs a client-side entity spawn (P-18), teleporting back on cancel needs a position
setter, duplicate consecutive packets aren't collapsed, and the cancel keybind can't be declared
yet. **Testing:** enable Blink, walk twenty blocks, disable it - you should rubberband back or
teleport forward depending on the adapter; the chat line reports the held count either way.
