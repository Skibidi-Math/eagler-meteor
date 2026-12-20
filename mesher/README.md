# mesher: the terrain mesher

Turns a section of terrain into 26.4's section format, off the game's thread (ADR 0023). The game
copies a section and its border into a flat `Snapshot`; the mesher builds the block and fluid faces,
lighting, face culling, visibility and the sorted translucent layer from `MeshTables` (built once
from the game's models). Each layer is its faces (32 bytes: the block's offset, color, the corners'
brightness and light, a quad index) then its table of distinct quads (128 bytes: corners and
texture coordinates), as the game's `SectionBufferBuilder` writes it. Only the solid and cutout
faces come grouped by facing; otherwise the output matches the game's compiler byte for byte (the
bytes the game leaves unwritten are zero).

`smokeMesher` compares it with the game's compiler on real worlds (26.4-pre-3: 17,889 sections, 0
differ); the game's switch for it is `Meshing.MESHES_GAME_FORMAT`.

In the browser it runs in Web Workers as `mesher.wasm` (~120 KB). On the desktop, and for meshes
needed at once, it runs in the game.

## Code map

- `SectionMesher`: meshes a `Snapshot` into a `MeshResult`.
- `MeshTables` and its `Builder`: the tables, as the game's side fills them.
- `MeshJobs`: a worker's side of the conversation (tables, meshes, re-sorts).
- `GameMath`: the game's position hash, random and table trigonometry, which meshes depend on.
- `Faces`: the face format, and each layer's quad table (model quads by the tables' id, fluids'
  quads by value, first-seen order).

## Invariants

- **Depends on nothing** but the JDK's basics and JSpecify (`BoundaryTest`).
- **Exact**: the desktop's `smokeMesher` compares every section with the game's compiler.
- **Allocation-free once warm** on the hot paths.

## How to test

```sh
./gradlew :mesher:check
./gradlew :app-desktop:smokeMesher   # a display: the game meshes varied worlds both ways
```
