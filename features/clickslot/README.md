# ClickSlot

Clicks one container slot over and over, with a delay. Status: FULL.

Mirrors DupersUnited's ClickSlot module (wtf.dupers.dupersunited.modules.glitcha.ClickSlotModule) and the click half of UI Utils' Fabricate Packet.

## What works

- Settings carry over as strings, the mod's own shape: `Slot` ("0"), `Count` ("1"), `Delay` ("50" milliseconds), `Loop` (off). Unreadable text falls back to those defaults and clamps - slot 0-90, count 1-10000, delay 0-10000 ms.
- Enabling says DupersUnited's line: `Clicking slot <slot> (x<count>)`. Every tick past the delay it sends one bare left-click pickup on the slot of the container you have open (your inventory when none is), the game's own click path, so the packet carries the menu's live state id exactly as a real pickup click does.
- The count runs out: `Loop` restarts it (a count of 0 with Loop on clicks forever, the mod's own edge), otherwise the module turns itself off with `Finished clicking.` A menu that closed, a slot past the menu's range, or leaving the world does the same.
- `.clickslot` while it runs restarts fresh, the mod's start(), without an off-then-on and its spurious `Finished clicking.`

## Gaps

- The mod's slot is a raw packet against the current sync id; the port goes through the game's own click path, so the packet always names the open menu - a fabricated sync id for another container is not offered (it would only desync the client's own bookkeeping).
- UI Utils' Fabricate Packet's raw sync-id/revision inputs have no counterpart for the same reason; `.click`/`.button` cover the fabrications that a server can actually see.

## Testing

Open a chest, enable with Slot `13`, Count `10`, Delay `100`: the chest slot is picked up and put down ten times over a second, then `Finished clicking.` shows and the module is off. Same with Loop on: the clicks restart every ten; Count `0` with Loop on never stops. `.clickslot 13 10 100` mid-run restarts the ten. Slot `999` reads as `90`; with a chest of 27 slots the first click refuses and the module turns off.
