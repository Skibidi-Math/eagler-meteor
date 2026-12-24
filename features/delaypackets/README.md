# Delay Packets

DupersUnited's PacketDelayModule (its GuiPacketDelayManager) Status: FULL.

Mirrors DupersUnited's PacketDelayModule (its GuiPacketDelayManager).


## What works

- While on, container click and container button packets are held back: cancelled on PACKET_SEND, kept in order, the mod's queue.
- Turning it off (or the `.delaypackets off` command) sends everything held, in order, through the facade - the mod's flush on resume. A re-enabled hold starts empty.
- `.delaypackets on|off|status` drives it from chat, like the mod's GUI button.
- The two packet kinds are two settings, the mod's screen's toggles.
- `All packets` holds every type the mod's DelayPackets module (F7) holds. The server will time you out if keep-alives are held too long.
- Joining or leaving a world turns the hold off and drops what was held.

## Gaps

- The mod's screen picks single packet types out of the long list; here it's all or the two container kinds.
- The mod's GUI-title filter (hold only while a named menu is open) and its DC & Send Packets button (release + disconnect) don't carry: the filter needs the open menu's title on the facade, the button is `.delaypackets off` then `.disconnect`.
