# Delay Packets

DupersUnited's PacketDelayModule, whole. Status: FULL.

Mirrors DupersUnited's PacketDelayModule and its blink (the PacketPauseKeybind and PacketPauseManager).


## What works

- The mod's packet list, all of it: every kind it registers, the same names (Position, Rotation, ClickSlot, KeepAlive, ...), each a setting toggled ALLOW or PAUSE — 40 kinds, the same order.
- The mod's two modes: DELAY ALL PACKETS (the default) holds every kind on the list while the blink is on; Select Packets holds only the kinds marked PAUSE.
- The blink: the module's toggle key, **F7** as the mod ships it, fires with the module off — press it and the targeted packets wait in the queue instead of going out ("Packets are now paused."), press it again and they go out in order ("Sent N packets.", "Packets are now resumed.").
- Shift with the key cancels: the queue is dropped, not sent ("Blink cancelled, cleared N packets."); Shift with nothing paused says "Cannot cancel packets because blink is not active."
- The module's own toggle (the menu's card, `.toggle delaypackets`) is the mod's button: it opens this screen — the packet list — and turns straight back off, exactly the mod's screen-opening toggle.
- The Clear Packets action sets every kind back to ALLOW.
- `.delaypackets <on|off|cancel|status>` drives the same blink from chat: on starts it, off sends what was held, cancel drops it, status says how many are held.
- Leaving the world drops what was held, quietly.
- The toggle key fires while a container screen is open (a chest, a shulker — the mod's KeybindManager allows exactly those), text boxes skipped, so the tutorial's "open chest → F7 → click → F7" works the same.

## 26.3 renames the port rides along with

- The mod's HandSwing (ServerboundSwingPacket) is **ServerboundPunchPacket** in 26.3; the kind follows the new name.
- A command can also go out as ServerboundChatCommandSignedPacket; CommandExec covers both.

## Gaps

- The mod's screen has a search box and two columns; the port's settings screen scrolls one column.
- The mod's mode button, switched from Select Packets back to DELAY ALL, also flips every kind to PAUSE (its own quirk); the port's Select packets setting doesn't.
- The queue is capped at 4096 (the oldest kept): the mod's was unbounded.
- The mod's *other* delay manager (GuiPacketDelayManager, the ClickSlot-macro pause with its GUI-title filter) isn't ported; the delaypackets README used to say its filter lived with the macro system, which it doesn't.
