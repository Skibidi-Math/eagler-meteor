# Meteor port conventions

How every module of the Meteor port is written. Read this fully before writing a module. The
port brings Meteor Client's feature set onto Incari's framework, as fresh code: no Meteor source
is copied, and no decompiled game code is committed (Incari's hard rules in `AGENTS.md` hold).

## Where things live

| Path | What |
| --- | --- |
| `meteor/` | The port layer (`meteorport.*`): the `MeteorGame` facade, views, utilities, commands |
| `features/<id>/` | One module per folder, Incari's feature layout (`features/<id>` project) |
| `docs/meteor/` | The port's docs: this file, PATCHES, PORT-STATUS, HOOK-INVENTORY |
| Meteor sources | `work/meteor-client/src/main/java/meteordevelopment/meteorclient/` — the **functional spec only** |

## The two base classes

Every ported module extends `meteorport.MeteorModule` (which extends `incari.framework.Module`):

```java
package meteorport.features.killaura;

import incari.framework.event.Events;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;
import meteorport.util.EntityUtils;
import meteorport.util.Rotations;

/** One sentence of what the module does (this javadoc becomes the README's body). */
public final class KillAura extends MeteorModule {

    private final FloatSetting range = settings().decimal("range", "Range", 0, 6, 0.1f, 4.5f);
    private final BooleanSetting players = settings().bool("players", "Players", true);

    public KillAura() {
        super("killaura", "Kill Aura", "Attacks the entities around you.", MeteorCategory.COMBAT);
        tickEveryTick();                    // subscribes onTick() while enabled
        on(Events.PACKET_SEND, this::onPacketSend);   // optional: extra events
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) return;           // always guard: null on the title screen
        meteorport.game.SelfView self = game.self();
        if (self == null || self.dead()) return;
        // ... module logic ...
    }

    private void onPacketSend(incari.framework.event.PacketEvent packet) {
        // ...
    }
}
```

Rules that come from the framework and the module menu:

- **Constructor declares everything**: id (lowercase, stable forever), display name, one-sentence
  description, `MeteorCategory`. Settings as `private final` fields built from `settings()`.
- **Listeners subscribe in the constructor** with `on(Events.X, this::handler)`. They run only
  while the module is enabled.
- **`meteor()` returns `null` before a world is joined.** Guard every listener.
- **`onEnable()`/`onDisable()`** run on toggle; use them for state resets (targets, timers).
- The id is the config key forever; Meteor's own ids are used where they're valid (`Ids.require`
  allows lowercase letters, digits, `_` and `-`; Meteor uses camelCase ids, the port uses the same
  words lowercased with underscores where needed).

## The game facade

`MeteorGame` (obtained from `meteor()`) extends the framework's `Game` and adds:

- `self()` -> `SelfView` or null: position, motion (`setVel`, `setY`, `addVel`), rotation,
  health/food/air, flags (`onGround`, `sprinting`, `touchingWater`, ...), inventory (`slot(i)`,
  `swapSlots`, `dropSlot`, `selectedSlot`), actions (`attack(id)`, `useItem()`, `useBlock(x,y,z,
  face, sneak)`, `swingHand`, `jump`, `respawn`, `raycast`), `ping()`, `gameMode()`, `openScreen()`.
- `worldView()` -> `WorldView` or null: `block(x,y,z)` -> `BlockStateView`, `raycast`, `dimension`,
  `difficulty`, `buildHeight`, `timeOfDay`.
- `entities()` -> fresh `List<EntityView>` per call; `entity(id)` for one.
- `sendPacket(PacketEvent)`, `sendChat(String)`, `disconnect(String)`, `tickDelta()`.

Slot indexes: 0-8 hotbar, 9-35 main inventory, 36-39 armor (feet, legs, chest, head), 40 offhand.
Item and block names are full ids (`minecraft:totem_of_undying`); compare exactly.

## Events the port added (on the framework's `Events`)

| Channel | Payload | Fired |
| --- | --- | --- |
| `PACKET_SEND` / `PACKET_RECEIVE` | `PacketEvent` (typeName, raw, `cancel()`) | per packet, before send / before apply |
| `MOVE` | `PlayerMove` (the step's velocity, `setX/Y/Z`, `cancel()`) | per physics step |
| `KNOCKBACK` | `Knockback` (`set`, `cancel()`) | when the server pushes the player |
| `CHAT_SEND` / `CHAT_RECEIVE` | `ChatEvent` (message, `setMessage`, `cancel()`) | per chat message |
| `BLOCK_BREAK` | `BlockBreak` (pos, blockName, progress, `cancel()`) | per mining tick |

Framework channels also available: `TICK`, `MOVEMENT` (key input), `CLICK`, `ATTACK`, `TURN`,
`CAMERA`, `WORLD` (world-space drawing), `OVERLAY` (screen-space drawing), `JOIN`, `LEAVE`,
`KILL`, `HELD_ITEM`, `CROSSHAIR`, `FIRE_OVERLAY`.

## Utilities (`meteorport.util`)

- `Rotations`: `queue(yaw, pitch, priority, ticks, snapView)`; the adapter puts the rotation in
  the movement packets. `Rotations.to(...)`/`toEntity(...)` compute directions. Priorities:
  `PRIORITY_LOW/MEDIUM/HIGH`.
- `InvUtils`: `select`, `move`, `drop`, `find`, `findHotbar`, `findInventory`, `selectItem` +
  `restore`, `holding`, `armorEmpty`.
- `EntityUtils`: `targets(game, range, filter)` (nearest first, friends excluded),
  `combatTarget(entity, players, animals, monsters, others)`, `isVisible(world, self, entity)`,
  `boxTop`, `closest`.
- `DamageUtils`: `explosionDamage(world, target, x, y, z, power)` (ranking, not a promise),
  `withArmor(damage, armorPoints, toughness, blastProtectionLevels)`, `CRYSTAL_POWER`, `BED_POWER`.
- `RenderUtils`: `box`, `line`, `entityBox`, `tracer`, `withAlpha` over the framework's
  `WorldCanvas` (in `Events.WORLD`; screen-space HUD text goes in `HudElement`s).
- `FriendSystem`: `isFriend(name)`, `add`, `remove`, `all`, `clear`.
- `Utils`: `Timer`, `randomInt`, `randomDouble`, `clamp`, `distanceSquared`, shared `RANDOM`.

## Categories

Meteor's category maps through `MeteorCategory`: COMBAT, MOVEMENT, RENDER (Visual), PLAYER
(Utility), WORLD (Utility), MISC (Utility), HUD.

## Settings

Use the framework's builders: `bool`, `integer`, `decimal` (float), `choice` (enum), `color`,
`action`, `grid`, `key`. `StringSetting` exists (framework, `settings().add(new StringSetting(...))`)
but the settings screen doesn't render it yet — until then, prefer choices and numbers; when a
module genuinely needs text (message spam, command names), declare the StringSetting and note the
gap in the module README. **No list settings yet**: entity/item/block whitelists become choices
over enums, booleans by group, or documented gaps.

Meteor settings without a builder equivalent are simplified, not dropped: keep the setting's
Meteor name in the id where possible so profiles stay close to Meteor's semantics.

## Structure of a feature folder

```
features/killaura/
  build.gradle.kts          # generated; api(project(":meteor"))
  README.md                 # what it does, what it ports, known gaps
  src/main/java/meteorport/features/killaura/
    package-info.java       # package javadoc: one sentence
    KillAura.java
```

The README must say: what the module does, which Meteor module it mirrors (Meteor's source path),
what works, what needs an adapter hook still missing (see PATCHES), and how to test it on a
server. Honesty about gaps is a rule: a module that needs a hook the adapter doesn't provide yet
says so in its README and throws nothing.

## What a 1:1 port means here

- Meteor's **behavior** is the spec: read Meteor's module source for its settings, defaults,
  thresholds, and logic, then implement the same behavior through the facade.
- Where Meteor touches the game directly (`mc.player.setVelocity(...)`), the port calls the
  matching facade method. Where Meteor's mixin needs a hook the adapter lacks, the module still
  compiles, its README lists the missing hook, and the logic that depends on it is guarded until
  the hook lands.
- No copying: behavior parity, not text parity. Javadoc and comments are written fresh.
- Performance rules from Incari hold: no per-frame allocation in render listeners, no blocking
  calls, no reflection, nothing copied from `work/`.
