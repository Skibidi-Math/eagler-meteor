# rust

- **Hook by name** where Horizon's catalog has the hook (`crates/horizon-mod-vocab/src/hooks/` in
  the fork; the build lists it as `native-hooks.json`): each injection names `hook` and
  `hook_version`, so a mod keeps building when Horizon moves (ADR 0068). A hook of the fork's own
  is targeted by function (`native_hooks::<file>::Game<'_>::native_<name>`). A hook Horizon lacks
  goes into the fork, offered upstream; then bump `horizon.revision`. Some hooks run only while a
  mod Horizon dispatches to listens (`render_player_post`, `living_death`...): Incari's mixins
  aren't among them, so check the call site (cosmetics turns its hook on in `begin_entity_frame`).
- **Never edit `work/horizon`** or carry patches to it: a change no mod can make is a commit to the
  fork and a pin bump.
- **It's the same client as the Java one** (ADR 0069): a screen of Incari's is a port of the Java
  screen, a mod a port of the Java module, with its README as the spec: same names, settings, text
  and layout. Mod ids are `incari_<module>`.
- **The client is `mods/incari`**: `core/` (`incari_core`) has no game types and is tested here;
  `glue.rs` (module `incari_client`) is its game side. Features read their settings with
  `incari_client::settings(id, ...)` and draw HUD elements with `incari_client::element(...)`
  (`PORTING.md`); every module, setting and HUD element is declared in `core/src/modules.rs` with
  the Java ids, so profiles read the same in both builds.
- **`runtime.rs` uses no game types**, so `rust/lib.rs` tests it alone. Helpers are a line or two
  over `incari_client`, Horizon's `native_*` helpers and the mod's runtime.
- **Hot paths don't allocate**: the `render_gui_post`, `render_frame_pre` and `client_tick_post`
  hooks run every frame or tick. Cache in thread-locals, never in locks: in the browser the
  window's thread is the page's, where a lock that waits traps.
- **Write it, don't copy it.** Horizon's own mods (horizon-rust/horizon-mods) are MIT; read them
  for the API, write Incari's own.
- Add a mod to `rust/lib.rs`, the table in `README.md`, and its module's row in
  `features/README.md`; its module to `core/src/modules.rs` if it's new.
- Test: `cargo test` and `cargo clippy --all-targets -- -D warnings` in `rust/`; the build with
  `./incari build --only rust`.
