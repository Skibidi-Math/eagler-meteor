# Anti Packet Kick

Attempts to prevent disconnection from large or malformed packets. Status: PARTIAL (guarded; needs the decode-error and packet-size hooks, P-46).

Mirrors Meteor's `AntiPacketKick` (src/main/java/meteordevelopment/meteorclient/systems/modules/misc/AntiPacketKick.java).

## What works

- The settings (catch exceptions, log exceptions) and the accessors (`catchingExceptions()`, `loggingExceptions()`) that the decode hook reads; the module subscribes to nothing, so it costs nothing while it waits. Nothing throws.

## Gaps

- Meteor wraps the connection's decode step: when a packet fails to decode (decompression bomb, oversized payload) the exception is caught and the packet dropped instead of the connection dying. The port's `PacketEvent` carries packets after they decoded fine, and a packet's size isn't visible on the events - both need the decode-error and packet-size hooks (P-46, Meteor's `ConnectionMixin`).

## Testing

Nothing observable until P-46, by design. After it: point the module at a server that sends an oversized packet on join; the connection should survive and, with log exceptions on, the drop is reported.
