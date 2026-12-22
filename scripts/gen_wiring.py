#!/usr/bin/env python3
"""Generates the wiring for Meteor port feature modules in the Incari fork.

Reads a manifest of (id, ClassName, meteor_category, one_sentence_description) from
scripts/meteor_modules.py, then for each module:
  - writes features/<id>/build.gradle.kts (api :meteor)
  - writes features/<id>/src/main/java/meteorport/features/<id>/package-info.java (if missing)
  - writes features/<id>/README.md (if missing)
and appends registrations to:
  - settings.gradle.kts            (include(":features:<id>"))
  - gradle/module-boundaries.txt   (":features:<id> :meteor :framework")
  - client/build.gradle.kts        (implementation(project(":features:<id>")))
  - client/src/main/java/incari/client/modules/Features.java  (regenerated wholesale)

Existing files are never overwritten (except Features.java, which is regenerated).
"""
import os
import sys

ROOT = os.environ.get("INCARI_ROOT", os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))))

# (id, ClassName, category, description)
MODULES = [
    # --- Combat (flagships are hand-written; the rest get full settings shells) ---
    ("killaura", "KillAura", "COMBAT", "Attacks the entities around you."),
    ("triggerbot", "TriggerBot", "COMBAT", "Attacks whatever your crosshair is over."),
    ("aimassist", "AimAssist", "COMBAT", "Helps your aim toward the nearest target."),
    ("velocity", "Velocity", "COMBAT", "Controls how much knockback pushes you."),
    ("criticals", "Criticals", "COMBAT", "Makes your hits land as criticals."),
    ("autototem", "AutoTotem", "COMBAT", "Keeps a totem of undying in your offhand."),
    ("autoweapon", "AutoWeapon", "COMBAT", "Swaps to your best weapon before a hit."),
    ("bowaimbot", "BowAimbot", "COMBAT", "Aims your bow or trident at a target."),
    ("bowspam", "BowSpam", "COMBAT", "Fires your bow continuously."),
    ("autolog", "AutoLog", "COMBAT", "Disconnects when your health drops too low."),
    ("autoexp", "AutoEXP", "COMBAT", "Repairs your armor with experience bottles."),
    ("autosurround", "Surround", "COMBAT", "Places blocks around you to take less blast damage."),
    ("autocity", "AutoCity", "COMBAT", "Breaks the blocks around a trapped target."),
    ("autotrap", "AutoTrap", "COMBAT", "Traps targets in blocks."),
    ("selftrap", "SelfTrap", "COMBAT", "Traps yourself in blocks."),
    ("selfweb", "SelfWeb", "COMBAT", "Places a cobweb at your feet."),
    ("holefiller", "HoleFiller", "COMBAT", "Fills the holes players stand in."),
    ("burrow", "Burrow", "COMBAT", "Places a block inside your own hitbox."),
    ("antianvil", "AntiAnvil", "COMBAT", "Prevents anvils placed above you from landing."),
    ("antibed", "AntiBed", "COMBAT", "Protects you from beds exploding in your dimension."),
    ("antianchor", "AntiAnchor", "COMBAT", "Protects you from respawn anchors exploding."),
    ("aura-bed", "BedAura", "COMBAT", "Places and breaks beds to damage targets."),
    ("crystalaura", "CrystalAura", "COMBAT", "Places and breaks end crystals to damage targets."),
    ("anchoraura", "AnchorAura", "COMBAT", "Places and breaks respawn anchors to damage targets."),
    ("autoanvil", "AutoAnvil", "COMBAT", "Drops anvils on targets."),
    ("quiver", "Quiver", "COMBAT", "Moves arrows into your offhand before a bow shot."),
    ("arrowdodge", "ArrowDodge", "COMBAT", "Steps aside when a projectile is about to hit."),
    ("attributeswap", "AttributeSwap", "COMBAT", "Swaps your gear to the strongest set for the fight."),
    ("autoarmor", "AutoArmor", "COMBAT", "Equips your best armor pieces."),
    ("autoweb", "AutoWeb", "COMBAT", "Places cobwebs at targets' feet."),
    ("offhand", "Offhand", "COMBAT", "Allows you to hold specified items in your offhand."),
    ("selfanvil", "SelfAnvil", "COMBAT", "Automatically places an anvil on you to prevent other players from going into your hole."),
    # --- Movement (Meteor's systems/modules/movement) ---
    ("airjump", "AirJump", "MOVEMENT", "Lets you jump in mid-air."),
    ("anchor", "Anchor", "MOVEMENT", "Stops your motion when you stop moving."),
    ("antivoid", "AntiVoid", "MOVEMENT", "Stops you from falling into the void."),
    ("autojump", "AutoJump", "MOVEMENT", "Jumps for you while you walk."),
    ("autowalk", "AutoWalk", "MOVEMENT", "Walks forward for you."),
    ("autowasp", "AutoWasp", "MOVEMENT", "Boosts your elytra when it dips."),
    ("blink", "Blink", "PACKET", "Holds your packets and sends them at once later."),
    ("clicktp", "ClickTP", "MOVEMENT", "Teleports to where you middle-click."),
    ("elytraboost", "ElytraBoost", "MOVEMENT", "Fires firework rockets as you fly."),
    ("entitycontrol", "EntityControl", "MOVEMENT", "Controls mounts better."),
    ("fastclimb", "FastClimb", "MOVEMENT", "Climbs ladders and vines faster."),
    ("flight", "Flight", "MOVEMENT", "Lets you fly."),
    ("guimove", "GUIMove", "MOVEMENT", "Lets you walk while screens are open."),
    ("highjump", "HighJump", "MOVEMENT", "Makes your jumps higher."),
    ("jesus", "Jesus", "MOVEMENT", "Walks on water and lava."),
    ("longjump", "LongJump", "MOVEMENT", "Makes your jumps carry you farther."),
    ("nofall", "NoFall", "MOVEMENT", "You take no fall damage."),
    ("noslow", "NoSlow", "MOVEMENT", "Using items no longer slows you."),
    ("parkour", "Parkour", "MOVEMENT", "Jumps at the edge of blocks for you."),
    ("reversestep", "ReverseStep", "MOVEMENT", "Lets you step down whole blocks instantly."),
    ("safewalk", "SafeWalk", "MOVEMENT", "Stops you from walking off edges."),
    ("scaffold", "Scaffold", "MOVEMENT", "Places blocks under you as you walk."),
    ("slippy", "Slippy", "MOVEMENT", "Makes the ground slippery like ice."),
    ("sneak", "Sneak", "MOVEMENT", "Sneaks for you without slowing your keys."),
    ("spider", "Spider", "MOVEMENT", "Lets you climb walls like a spider."),
    ("sprint", "Sprint", "MOVEMENT", "Sprints for you."),
    ("step", "Step", "MOVEMENT", "Lets you step up whole blocks instantly."),
    ("tridentboost", "TridentBoost", "MOVEMENT", "Riptide tridents boost you without water."),
    # --- Render (Meteor's systems/modules/render) ---
    ("esp", "ESP", "RENDER", "Draws boxes around the entities you choose."),
    ("tracers", "Tracers", "RENDER", "Draws lines to the entities you choose."),
    ("nametags", "Nametags", "RENDER", "Shows richer name tags above entities."),
    ("chams", "Chams", "RENDER", "Draws entities through walls in your color."),
    ("xray", "Xray", "RENDER", "Shows ores through the world."),
    ("storageesp", "StorageESP", "RENDER", "Draws boxes around storage blocks."),
    ("holeesp", "HoleESP", "RENDER", "Draws boxes around blast-proof holes."),
    ("cityesp", "CityESP", "RENDER", "Draws boxes on the blocks holding targets up."),
    ("tunnelesp", "TunnelESP", "RENDER", "Draws boxes around 1x2 tunnels."),
    ("voidesp", "VoidESP", "RENDER", "Draws boxes under holes that drop into the void."),
    ("trajectories", "Trajectories", "RENDER", "Predicts thrown projectiles' paths."),
    ("breadcrumbs", "Breadcrumbs", "RENDER", "Draws the path you have walked."),
    ("trail", "Trail", "RENDER", "Draws a line behind your projectiles."),
    ("breakindicators", "BreakIndicators", "RENDER", "Shows how far blocks are broken."),
    ("lightoverlay", "LightOverlay", "RENDER", "Marks blocks where monsters can spawn."),
    ("logoutspots", "LogoutSpots", "RENDER", "Marks where players logged out."),
    ("itemhighlight", "ItemHighlight", "RENDER", "Highlights dropped items you pick up."),
    ("handview", "HandView", "RENDER", "Shows your offhand item in your main view."),
    ("entityowner", "EntityOwner", "RENDER", "Shows who owns the entity you look at."),
    ("bettertab", "BetterTab", "RENDER", "Makes the player list read better."),
    ("bettertooltips", "BetterTooltips", "RENDER", "Shows extra details in item tooltips."),
    ("bossstack", "BossStack", "RENDER", "Stacks boss bars smaller."),
    ("timechanger", "TimeChanger", "RENDER", "Changes the time of day you see."),
    ("cameratweaks", "CameraTweaks", "RENDER", "Controls your camera's distance and clipping."),
    ("blur", "Blur", "RENDER", "Blurs the world behind screens."),
    ("itemphysics", "ItemPhysics", "RENDER", "Drops items that tumble like physics objects."),
    ("popchams", "PopChams", "RENDER", "Draws a burst where totems pop."),
    ("freecam", "Freecam", "RENDER", "Lets your camera leave your body."),
    ("wallhack", "WallHack", "RENDER", "Makes blocks translucent."),
    # --- Player (Meteor's systems/modules/player) ---
    ("airplace", "AirPlace", "PLAYER", "Lets you place blocks in the air."),
    ("antiafk", "AntiAFK", "PLAYER", "Moves you slightly so the server never idles you."),
    ("antihunger", "AntiHunger", "PLAYER", "Tricks the server into draining hunger slower."),
    ("autoclicker", "AutoClicker", "PLAYER", "Clicks for you at a set rate."),
    ("autoeat", "AutoEat", "PLAYER", "Eats for you when you get hungry."),
    ("autofish", "AutoFish", "PLAYER", "Fishes for you."),
    ("autogap", "AutoGap", "PLAYER", "Eats golden apples when your health drops."),
    ("automend", "AutoMend", "PLAYER", "Mends your armor with experience for you."),
    ("autoreplenish", "AutoReplenish", "PLAYER", "Restocks your hotbar from your inventory."),
    ("autorespawn", "AutoRespawn", "PLAYER", "Respawns you at once after death."),
    ("autotool", "AutoTool", "PLAYER", "Swaps to the best tool for the block you break."),
    ("breakdelay", "BreakDelay", "PLAYER", "Controls the delay between block breaks."),
    ("chestswap", "ChestSwap", "PLAYER", "Swaps your chestplate for an elytra and back."),
    ("expthrower", "EXPThrower", "PLAYER", "Throws experience bottles for you."),
    ("fakeplayer", "FakePlayer", "PLAYER", "Spawns a test dummy to practice on."),
    ("fastuse", "FastUse", "PLAYER", "Uses items faster."),
    ("ghosthand", "GhostHand", "PLAYER", "Lets you reach blocks behind other blocks."),
    ("instantrebreak", "InstantRebreak", "PLAYER", "Re-breaks blocks the tick they return."),
    ("liquidinteract", "LiquidInteract", "PLAYER", "Lets you place blocks on liquids."),
    ("middleclickextra", "MiddleClickExtra", "PLAYER", "Middle click picks blocks or copies names."),
    ("multitask", "Multitask", "PLAYER", "Lets you mine and eat at once."),
    ("nameprotect", "NameProtect", "PLAYER", "Hides your name on your own screen."),
    ("nointeract", "NoInteract", "PLAYER", "Stops you from touching blocks you choose."),
    ("nominingtrace", "NoMiningTrace", "PLAYER", "Stops servers from seeing your block picks."),
    ("norotate", "NoRotate", "PLAYER", "Rejects the server's forced rotations."),
    ("nostatuseffects", "NoStatusEffects", "PLAYER", "Hides status effect overlays."),
    ("portals", "Portals", "PLAYER", "Lets you stay in control inside portals."),
    ("potionsaver", "PotionSaver", "PLAYER", "Freezes your potion timers while you stand still."),
    ("reach", "Reach", "PLAYER", "Extends how far you can reach."),
    ("rotation", "Rotation", "PLAYER", "Sends fake rotations to the server."),
    ("speedmine", "SpeedMine", "PLAYER", "Mines blocks faster."),
    # --- World (Meteor's systems/modules/world) ---
    ("ambience", "Ambience", "WORLD", "Changes the sky and weather you see."),
    ("autobreed", "AutoBreed", "WORLD", "Feeds nearby animals to breed them."),
    ("autobrewer", "AutoBrewer", "WORLD", "Brews potions for you."),
    ("automount", "AutoMount", "WORLD", "Mounts and dismounts entities for you."),
    ("autonametag", "AutoNametag", "WORLD", "Names animals with name tags for you."),
    ("autoshearer", "AutoShearer", "WORLD", "Shears sheep for you."),
    ("autosign", "AutoSign", "WORLD", "Fills signs with your text for you."),
    ("autosmelter", "AutoSmelter", "WORLD", "Feeds furnaces for you."),
    ("buildheight", "BuildHeight", "WORLD", "Lets you place above the build height limit."),
    ("collisions", "Collisions", "WORLD", "Changes what blocks collide with you."),
    ("echestfarmer", "EChestFarmer", "WORLD", "Farms ender chests for you."),
    ("endermanlook", "EndermanLook", "WORLD", "Stops endermen from getting angry at your view."),
    ("excavator", "Excavator", "WORLD", "Breaks an area of blocks for you."),
    ("flamethrower", "Flamethrower", "WORLD", "Sets mobs on fire for you."),
    ("highwaybuilder", "HighwayBuilder", "WORLD", "Builds travel highways for you."),
    ("infinityminer", "InfinityMiner", "WORLD", "Mines a loop of blocks for you forever."),
    ("liquidfiller", "LiquidFiller", "WORLD", "Fills nearby liquids with blocks."),
    ("noghostblocks", "NoGhostBlocks", "WORLD", "Removes blocks the server refused to break."),
    ("nuker", "Nuker", "WORLD", "Breaks every block around you."),
    ("packetmine", "PacketMine", "PACKET", "Breaks a chosen block with packets."),
    ("spawnproofer", "SpawnProofer", "WORLD", "Lights up blocks where monsters can spawn."),
    ("stashfinder", "StashFinder", "WORLD", "Finds and remembers storage blocks."),
    ("timer", "Timer", "WORLD", "Speeds up or slows down the game's clock."),
    ("veinminer", "VeinMiner", "WORLD", "Breaks whole veins of ore for you."),
    # --- Misc (Meteor's systems/modules/misc) ---
    ("antipacketkick", "AntiPacketKick", "PACKET", "Stops huge packets from kicking you."),
    ("autoreconnect", "AutoReconnect", "MISC", "Rejoins the server after a disconnect."),
    ("betterbeacons", "BetterBeacons", "MISC", "Shows beacons' effects without standing in them."),
    ("betterchat", "BetterChat", "MISC", "Makes chat read and filter better."),
    ("bookbot", "BookBot", "MISC", "Writes books for you."),
    ("discordpresence", "DiscordPresence", "MISC", "Shows what you're doing in Discord."),
    ("inventorytweaks", "InventoryTweaks", "MISC", "Keeps your inventory tidy for you."),
    ("messageaura", "MessageAura", "MISC", "Sends a message to everyone near you."),
    ("notebot", "Notebot", "MISC", "Plays songs on note blocks."),
    ("notifier", "Notifier", "MISC", "Tells you when things happen."),
    ("packetcanceller", "PacketCanceller", "PACKET", "Drops the packets you choose."),
    ("packetlogger", "PacketLogger", "PACKET", "Logs the packets you choose."),
    ("serverspoof", "ServerSpoof", "MISC", "Spoofs what the server learns about your client."),
    ("soundblocker", "SoundBlocker", "MISC", "Mutes the sounds you choose."),
    ("spam", "Spam", "MISC", "Sends messages over and over."),
    # --- HUD (Meteor's systems/hud/elements) ---
    ("activemodules", "ActiveModules", "HUD", "Lists the modules you have on."),
    ("combathud", "CombatHUD", "HUD", "Shows who you're fighting and their health."),
    ("compasshud", "CompassHUD", "HUD", "Shows the direction you face as a compass strip."),
    ("holehud", "HoleHUD", "HUD", "Shows whether you stand in a blast-proof hole."),
    ("inventoryhud", "InventoryHUD", "HUD", "Shows your inventory on screen."),
    ("itemhud", "ItemHUD", "HUD", "Shows your held item's count and durability."),
    ("lagnotifier", "LagNotifier", "HUD", "Tells you when the server stops sending."),
    ("moduleinfos", "ModuleInfos", "HUD", "Shows what some modules are doing right now."),
    ("playermodel", "PlayerModel", "HUD", "Draws your player model on screen."),
    ("playerradar", "PlayerRadar", "HUD", "Shows nearby players as a list with distances."),
    ("potiontimers", "PotionTimers", "HUD", "Shows your potion timers."),
    ("texthud", "TextHud", "HUD", "Shows lines of text you write with live values."),
    # --- Port infrastructure ---
    ("commandhost", "CommandHost", "MISC", "Handles the port's chat commands."),
    # --- Packet (the packet tools' own menu group: the mods' packet work) ---
    ("firewall", "Firewall", "PACKET", "Rules for the packets you send: allow, drop, delay, log."),
    ("clickslot", "ClickSlot", "PACKET", "Clicks one container slot over and over, with a delay."),
    ("payall", "PayAll", "PACKET", "Scans the online players and pays each of them."),
    ("dropall", "DropAll", "UTILITY", "Drops every item in your inventory, one slot at a time."),
    ("tpscounter", "TPSCounter", "HUD", "Estimates the server's TPS on your HUD."),
    ("autologin", "AutoLogin", "MISC", "Registers and logs you in on auth servers by itself."),
]

CAT_TO_CLASS = {
    "COMBAT": "Combat", "MOVEMENT": "Movement", "RENDER": "Render",
    "PLAYER": "Utility", "WORLD": "Utility", "MISC": "Utility", "HUD": "HUD",
}

# The 39 upstream Incari features, in menu order (canonical — never parsed back from the file).
INCARI_MODULES = [
    ("togglesprint", "incari.features.togglesprint.ToggleSprint"),
    ("keystrokes", "incari.features.keystrokes.Keystrokes"),
    ("cps", "incari.features.cps.Cps"),
    ("fpsdisplay", "incari.features.fpsdisplay.FpsDisplay"),
    ("reachdisplay", "incari.features.reachdisplay.ReachDisplay"),
    ("coordinates", "incari.features.coordinates.Coordinates"),
    ("armorpotionview", "incari.features.armorpotionview.ArmorPotionView"),
    ("shieldtotem", "incari.features.shieldtotem.ShieldTotem"),
    ("saturation", "incari.features.saturation.Saturation"),
    ("customscoreboard", "incari.features.customscoreboard.CustomScoreboard"),
    ("minimap", "incari.features.minimap.Minimap"),
    ("cooldownindicator", "incari.features.cooldownindicator.CooldownIndicator"),
    ("hiteffects", "incari.features.hiteffects.HitEffects"),
    ("hitboxes", "incari.features.hitboxes.HitboxesModule"),
    ("fastcrystal", "incari.features.fastcrystal.FastCrystal"),
    ("oldanimations", "incari.features.oldanimations.OldAnimations"),
    ("freelook", "incari.features.freelook.Freelook"),
    ("zoom", "incari.features.zoom.Zoom"),
    ("crosshair", "incari.features.crosshair.CrosshairEditor"),
    ("lowshield", "incari.features.lowshield.LowShield"),
    ("shortitems", "incari.features.shortitems.ShortItems"),
    ("weatherchanger", "incari.features.weatherchanger.WeatherChanger"),
    ("fullbright", "incari.features.fullbright.Fullbright"),
    ("nofog", "incari.features.nofog.NoFog"),
    ("motionblur", "incari.features.motionblur.MotionBlurModule"),
    ("customsky", "incari.features.customsky.CustomSky"),
    ("blockoutline", "incari.features.blockoutline.BlockOutline"),
    ("hitcolor", "incari.features.hitcolor.HitColor"),
    ("glintcolor", "incari.features.glintcolor.EnchantGlint"),
    ("oldtextures", "incari.features.oldtextures.OldTextures"),
    ("theme", "incari.features.theme.ThemeEditor"),
    ("clearchat", "incari.features.clearchat.ClearChat"),
    ("lowfire", "incari.features.lowfire.LowFire"),
    ("nohurtcam", "incari.features.nohurtcam.NoHurtCam"),
    ("norender", "incari.features.norender.NoRenderModule"),
    ("waypoints", "incari.features.waypoints.WaypointsModule"),
    ("schematics", "incari.features.schematics.SchematicsModule"),
    ("replay", "incari.features.replay.ReplayModule"),
    ("shulkertooltips", "incari.features.shulkertooltips.ShulkerTooltips"),
]

FEATURES_JAVA = """package incari.client.modules;

// Every feature module in the build, in the order the module menu lists them within a category.
// Regenerated by scripts/gen_wiring.py for the Meteor port; the Meteor port's modules are the
// meteorport.features.* lines at the end (docs/meteor/).

{INCARI_IMPORTS}

{METEOR_IMPORTS}

import incari.framework.Module;
import java.util.List;

final class Features {{

    private Features() {{}}

    /** A new instance of each. */
    static List<Module> all() {{
        return List.of(
{NEWS_BLOCK}
                );
    }}
}}
"""

BUILD_GRADLE = """plugins {{
    `java-library`
}}

// {name}: {description}
// A Meteor port module: it sees the port layer and nothing else (docs/meteor/CONVENTIONS.md).
dependencies {{
    api(project(":meteor"))

    testImplementation(testFixtures(project(":framework")))
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.assertj)
}}
"""

PACKAGE_INFO = """/**
 * {name}: {description}
 */
package meteorport.features.{id};
"""

README = """# {name}

{description}

Mirrors Meteor's `{meteor_class}` ({meteor_path}).

## Port status

{status}

## Testing

On your own server: {test}
"""


def meteor_class_for(mod_id):
    for mid, cls, cat, desc in MODULES:
        if mid == mod_id:
            return cls
    return None


def main():
    only = sys.argv[1].split(",") if len(sys.argv) > 1 else None
    for mod_id, cls, category, description in MODULES:
        if only and mod_id not in only:
            continue
        folder = os.path.join(ROOT, "features", mod_id)
        java_dir = os.path.join(folder, "src", "main", "java", "meteorport", "features", mod_id)
        os.makedirs(java_dir, exist_ok=True)

        build_path = os.path.join(folder, "build.gradle.kts")
        if not os.path.exists(build_path):
            with open(build_path, "w") as f:
                f.write(BUILD_GRADLE.format(name=cls, description=description))

        pkg_path = os.path.join(java_dir, "package-info.java")
        if not os.path.exists(pkg_path):
            with open(pkg_path, "w") as f:
                f.write(PACKAGE_INFO.format(id=mod_id, name=cls, description=description))

        readme_path = os.path.join(folder, "README.md")
        if not os.path.exists(readme_path):
            meteor_class = cls
            meteor_path = f"src/main/java/meteordevelopment/meteorclient/systems/modules/{category.lower()}/{meteor_class}.java"
            if category == "HUD":
                meteor_path = f"src/main/java/meteordevelopment/meteorclient/systems/hud/elements/{meteor_class}Hud.java"
            with open(readme_path, "w") as f:
                f.write(README.format(
                    name=cls, description=description,
                    meteor_class=meteor_class, meteor_path=meteor_path,
                    status="Shipped with the port scaffold; see the module's javadoc for behavior parity notes.",
                    test="join the world, enable the module in the menu, and exercise it against a spawned target.",
                ))

        # settings.gradle.kts include
        settings_path = os.path.join(ROOT, "settings.gradle.kts")
        with open(settings_path) as f:
            settings = f.read()
        include_line = f'include(":features:{mod_id}")'
        if include_line not in settings:
            settings = settings.replace(
                'include(":features:shulkertooltips")',
                f'include(":features:shulkertooltips")\n\n// Meteor port modules (docs/meteor/).\n{include_line}',
                1,
            )
            if include_line not in settings:
                settings += f"\n{include_line}\n"
            with open(settings_path, "w") as f:
                f.write(settings)

        # module-boundaries.txt
        boundaries_path = os.path.join(ROOT, "gradle", "module-boundaries.txt")
        with open(boundaries_path) as f:
            boundaries = f.read()
        boundary_line = f":features:{mod_id} :meteor :framework"
        if boundary_line not in boundaries:
            if not boundaries.endswith("\n"):
                boundaries += "\n"
            boundaries += f"\n// Meteor port modules (docs/meteor/).\n:features:{mod_id} :meteor :framework\n"
            with open(boundaries_path, "w") as f:
                f.write(boundaries)

        # client/build.gradle.kts dependency
        client_build_path = os.path.join(ROOT, "client", "build.gradle.kts")
        with open(client_build_path) as f:
            client_build = f.read()
        dep_line = f'    implementation(project(":features:{mod_id}"))'
        if dep_line not in client_build:
            client_build = client_build.replace(
                '    implementation(project(":features:shulkertooltips"))',
                f'    implementation(project(":features:shulkertooltips"))\n\n    // Meteor port modules (docs/meteor/).\n{dep_line}',
                1,
            )
            if dep_line not in client_build:
                client_build += f"\n{dep_line}\n"
            with open(client_build_path, "w") as f:
                f.write(client_build)

    # :meteor itself gets registered once
    settings_path = os.path.join(ROOT, "settings.gradle.kts")
    with open(settings_path) as f:
        settings = f.read()
    if 'include(":meteor")' not in settings:
        settings = settings.replace(
            'include(":framework")',
            'include(":framework")\n\n// The Meteor port layer (docs/meteor/).\ninclude(":meteor")',
            1,
        )
        with open(settings_path, "w") as f:
            f.write(settings)
    boundaries_path = os.path.join(ROOT, "gradle", "module-boundaries.txt")
    with open(boundaries_path) as f:
        boundaries = f.read()
    if ":meteor :framework" not in boundaries:
        boundaries = boundaries.replace(":framework            -", ":framework            -\n:meteor               :framework", 1)
        if ":meteor :framework" not in boundaries:
            boundaries += "\n:meteor :framework\n"
        with open(boundaries_path, "w") as f:
            f.write(boundaries)

    # Features.java regenerated wholesale from the canonical lists.
    features_java_path = os.path.join(ROOT, "client", "src", "main", "java", "incari", "client", "modules", "Features.java")
    meteor_ids = [m[0] for m in MODULES if not only or m[0] in only]
    seen_classes = set()
    entries = []
    incari_imports = []
    meteor_imports = []
    for _, fqcn in INCARI_MODULES:
        cls = fqcn.split(".")[-1]
        if cls not in seen_classes:
            seen_classes.add(cls)
            incari_imports.append(f"import {fqcn};")
            entries.append(f"new {cls}()")
    for mid in meteor_ids:
        cls = meteor_class_for(mid)
        if cls in seen_classes:
            continue
        seen_classes.add(cls)
        # Java packages can't carry hyphens: folder ids do (aura-bed -> aurabed).
        pkg = mid.replace("-", "")
        meteor_imports.append(f"import meteorport.features.{pkg}.{cls};")
        entries.append(f"new {cls}()")
    news_block = ",\n".join(f"                {entry}" for entry in entries)
    with open(features_java_path, "w") as f:
        f.write(FEATURES_JAVA.format(
            INCARI_IMPORTS="\n".join(incari_imports),
            METEOR_IMPORTS="\n".join(meteor_imports),
            NEWS_BLOCK=news_block,
        ))

    print(f"Wired {len(meteor_ids)} modules: {', '.join(meteor_ids)}")


if __name__ == "__main__":
    main()
