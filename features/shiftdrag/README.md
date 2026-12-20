# shiftdrag: Shift Drag

Hold Shift, press the left button on a slot and sweep across others: each slot's stack is moved as
a Shift+click would move it, once as the pointer enters it. Empty slots are skipped; without Shift
at the press, or with items on the pointer, the game's own drags work as before. The creative
inventory's delete slot is never swept. ([ADR 0082](../../docs/adr/0082-shift-drag.md))

No settings beyond the toggle key. The Rust build's port works in container screens only, not the
creative inventory.

```sh
./gradlew :features:shiftdrag:check
```
