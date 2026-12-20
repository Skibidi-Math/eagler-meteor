# ADR 0082: Shift Drag, a quick move for every slot swept

- Status: accepted
- Date: 2026-12-09
- Builds on: ADR 0046 (module framework), ADR 0054 (screen modules)

## Context

Moving a full inventory into a chest takes one Shift+click a slot. Desktop clients and inventory
mods let Shift and a held left button sweep across slots instead, and players coming from them
press it by reflex (issue #37). The game has nothing for it: with an empty cursor a left drag does
nothing, and with items on the cursor it spreads them.

## Decision

- **A module, Shift Drag** (`features/shiftdrag`, Utility, off like every module). A Shift+left
  press on a slot with an empty cursor starts a sweep; the game quick-moves that slot itself. Each
  other slot the pointer then enters with the button held is quick-moved once, if it holds
  anything, with the same `QUICK_MOVE` click a Shift+click sends: the slot's own rule says where
  the stack goes, and the server sees ordinary clicks.
- **Event `SLOT_SWEEP`** (`SlotSweep`): the left button's press and drags over a container screen,
  with Shift, whether the cursor carries items, the slot under the pointer and whether it holds
  anything. A listener asks for a quick move; the state of a sweep is the module's.
- **Two hooks** in `AbstractContainerScreen` (`mouseClicked`, `mouseDragged`), through
  `incari.client.modules.ModuleSlots`. A slot moved by the sweep ends the drag's handling, so the
  game's own drag never runs alongside it.
- **The creative inventory's delete slot is never swept**: it shows the item grid's first item,
  and a Shift+click on it empties the whole inventory.

## Consequences

- Without Shift at the press, or with items on the cursor, the game's drags are untouched.
- A fast sweep can skip a slot the pointer crosses between two mouse events; the game reports the
  pointer where it is, not the path it took.
- One patch, 7 lines.
- In the Rust build (`rust/mods/shiftdrag`) it hooks Horizon's screen press and drag, but reads the
  hovered slot and clicks through Horizon's own container screen: the fork has no `native_*`
  helpers for them yet. The creative inventory isn't swept there.
