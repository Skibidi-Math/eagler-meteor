# Anti Packet Kick

Attempts to prevent disconnection from large or malformed packets. Status: PARTIAL (the decode-error hook works; the compression-limit and bundle-size side of Meteor's mixins is still P-46).

Mirrors Meteor's `AntiPacketKick` (src/main/java/meteordevelopment/meteorclient/systems/modules/misc/AntiPacketKick.java).

## What works

- The exception-catch hook at the head of the connection's `exceptionCaught`: when a packet fails to decode (decompression bomb, oversized payload, malformed chunk) and catch exceptions is on, the module swallows the error before the game's own handler disconnects, exactly where Meteor's `ConnectionMixin` sits. `TimeoutException` and `SkipPacketEncoderException` still kill the connection, as in Meteor.
- Log exceptions reports each swallowed error to the client log, Meteor's `LOGGER.error`.
- The settings match Meteor's: catch exceptions (off), log exceptions (on, shown when catching).

## Gaps

- Meteor also raises the compression limit and the bundle size on the decode pipeline, so oversized-but-decodable packets pass without throwing; the port has no patch there yet (P-46's `CompressionDecoderMixin` half).

## Testing

On your own server: enable catch exceptions and feed the client a malformed packet (a modified server, or a proxy that truncates one). The connection should survive where it would die without the module, and with log exceptions on the client log shows `Caught exception:`.
