rootProject.name = "incari"

pluginManagement {
    repositories {
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        mavenCentral()
        // ViaVersion, ViaBackwards and ViaRewind, and nothing else.
        maven("https://repo.viaversion.com") {
            content { includeGroup("com.viaversion") }
        }
    }
}

// Every module and what it may depend on is listed in gradle/module-boundaries.txt;
// `./gradlew checkModuleBoundaries` (part of `check`) fails on anything else.

// Tools: the build CLI and its helpers. Run on a normal JVM, never shipped.
include(":tools:build")
include(":tools:survey")
include(":tools:copycheck")
include(":tools:webbuild")
include(":tools:teavm-patches")
include(":tools:shaders")
include(":tools:sprites")
include(":tools:wsbridge")
include(":tools:onlinedev")

// The platform layer (ARCHITECTURE.md, layer 1).
include(":platform-api")
include(":platform-desktop")
include(":platform-web")
// The JDK pieces TeaVM lacks, for the browser build.
include(":web-classlib")

// The game: the patched vendor tree from work/client plus the Incari code it calls.
include(":client")

// The terrain mesher: no game types, so it also compiles alone for the page's workers.
include(":mesher")

// Incari accounts and the online service, client side (ADR 0058): no game types.
include(":online")

// The module framework (ADR 0046) and the features built on it, one project each.
include(":framework")
include(":features:togglesprint")
include(":features:lowfire")
include(":features:nohurtcam")
include(":features:clearchat")
include(":features:armorpotionview")
include(":features:customscoreboard")
include(":features:waypoints")
include(":features:minimap")
include(":features:fpsdisplay")
include(":features:cps")
include(":features:reachdisplay")
include(":features:keystrokes")
include(":features:coordinates")
include(":features:shieldtotem")
include(":features:cooldownindicator")
include(":features:crosshair")
include(":features:freelook")
include(":features:zoom")
include(":features:saturation")
include(":features:weatherchanger")
include(":features:lowshield")
include(":features:shortitems")
include(":features:oldtextures")
include(":features:oldanimations")
include(":features:shulkertooltips")
include(":features:shiftdrag")
include(":features:theme")
include(":features:blockoutline")
include(":features:hitcolor")
include(":features:glintcolor")
include(":features:hiteffects")
include(":features:fullbright")
include(":features:nofog")
include(":features:replay")
include(":features:motionblur")
include(":features:customsky")
include(":features:hitboxes")
include(":features:schematics")
include(":features:norender")
include(":features:fastcrystal")

// Graphics backends under the game's GpuDevice API (the desktop keeps Mojang's own).
include(":render-webgl2")

// The network transport under the game's Netty pipeline (WebSocket, the Eagler handshake).
include(":net")
// The Via stack in the client: talks to servers of other versions (ADR 0017).
include(":via")

// Entry points: one game, one platform each.
include(":app-desktop")
include(":app-web")

// The Meteor port layer (docs/meteor/).
include(":meteor")

// Meteor port modules (docs/meteor/).
include(":features:commandhost")
include(":features:firewall")
include(":features:clickslot")
include(":features:payall")
// DupersUnited mod modules (docs/meteor/PARITY.md).
include(":features:watermark")
// DupersUnited mod modules (docs/meteor/PARITY.md).
include(":features:enabledmodules")
// DupersUnited mod modules (docs/meteor/PARITY.md).
include(":features:delaypackets")
// DupersUnited mod modules (docs/meteor/PARITY.md).
include(":features:chatstacker")
// DupersUnited mod modules (docs/meteor/PARITY.md).
include(":features:namechanger")
// DupersUnited mod modules (docs/meteor/PARITY.md).
include(":features:serveralerts")
// DupersUnited mod modules (docs/meteor/PARITY.md).
include(":features:warnunsafe")
// DupersUnited mod modules (docs/meteor/PARITY.md).
include(":features:blockesp")
// DupersUnited mod modules (docs/meteor/PARITY.md).
include(":features:notexturerotations")
// DupersUnited mod modules (docs/meteor/PARITY.md).
include(":features:vanillafly")
// DupersUnited mod modules (docs/meteor/PARITY.md).
include(":features:propaganda")
// DupersUnited mod modules (docs/meteor/PARITY.md).
include(":features:macrogui")
// DupersUnited mod modules (docs/meteor/PARITY.md).
include(":features:hideplayers")
// DupersUnited mod modules (docs/meteor/PARITY.md).
include(":features:anysign")
// DupersUnited mod modules (docs/meteor/PARITY.md).
include(":features:brandspoof")
// DupersUnited mod modules (docs/meteor/PARITY.md).
include(":features:rpbypass")
include(":features:dropall")
include(":features:tpscounter")
include(":features:autologin")

// Meteor port modules (docs/meteor/).
include(":features:texthud")

// Meteor port modules (docs/meteor/).
include(":features:potiontimers")

// Meteor port modules (docs/meteor/).
include(":features:playerradar")

// Meteor port modules (docs/meteor/).
include(":features:playermodel")

// Meteor port modules (docs/meteor/).
include(":features:moduleinfos")

// Meteor port modules (docs/meteor/).
include(":features:lagnotifier")

// Meteor port modules (docs/meteor/).
include(":features:itemhud")

// Meteor port modules (docs/meteor/).
include(":features:inventoryhud")

// Meteor port modules (docs/meteor/).
include(":features:holehud")

// Meteor port modules (docs/meteor/).
include(":features:compasshud")

// Meteor port modules (docs/meteor/).
include(":features:combathud")

// Meteor port modules (docs/meteor/).
include(":features:activemodules")

// Meteor port modules (docs/meteor/).
include(":features:spam")

// Meteor port modules (docs/meteor/).
include(":features:soundblocker")

// Meteor port modules (docs/meteor/).
include(":features:serverspoof")

// Meteor port modules (docs/meteor/).
include(":features:packetlogger")

// Meteor port modules (docs/meteor/).
include(":features:packetcanceller")

// Meteor port modules (docs/meteor/).
include(":features:notifier")

// Meteor port modules (docs/meteor/).
include(":features:notebot")

// Meteor port modules (docs/meteor/).
include(":features:messageaura")

// Meteor port modules (docs/meteor/).
include(":features:inventorytweaks")

// Meteor port modules (docs/meteor/).
include(":features:discordpresence")

// Meteor port modules (docs/meteor/).
include(":features:bookbot")

// Meteor port modules (docs/meteor/).
include(":features:betterchat")

// Meteor port modules (docs/meteor/).
include(":features:betterbeacons")

// Meteor port modules (docs/meteor/).
include(":features:autoreconnect")

// Meteor port modules (docs/meteor/).
include(":features:antipacketkick")

// Meteor port modules (docs/meteor/).
include(":features:veinminer")

// Meteor port modules (docs/meteor/).
include(":features:timer")

// Meteor port modules (docs/meteor/).
include(":features:stashfinder")

// Meteor port modules (docs/meteor/).
include(":features:spawnproofer")

// Meteor port modules (docs/meteor/).
include(":features:packetmine")

// Meteor port modules (docs/meteor/).
include(":features:nuker")

// Meteor port modules (docs/meteor/).
include(":features:noghostblocks")

// Meteor port modules (docs/meteor/).
include(":features:liquidfiller")

// Meteor port modules (docs/meteor/).
include(":features:infinityminer")

// Meteor port modules (docs/meteor/).
include(":features:highwaybuilder")

// Meteor port modules (docs/meteor/).
include(":features:flamethrower")

// Meteor port modules (docs/meteor/).
include(":features:excavator")

// Meteor port modules (docs/meteor/).
include(":features:endermanlook")

// Meteor port modules (docs/meteor/).
include(":features:echestfarmer")

// Meteor port modules (docs/meteor/).
include(":features:collisions")

// Meteor port modules (docs/meteor/).
include(":features:buildheight")

// Meteor port modules (docs/meteor/).
include(":features:autosmelter")

// Meteor port modules (docs/meteor/).
include(":features:autosign")

// Meteor port modules (docs/meteor/).
include(":features:autoshearer")

// Meteor port modules (docs/meteor/).
include(":features:autonametag")

// Meteor port modules (docs/meteor/).
include(":features:automount")

// Meteor port modules (docs/meteor/).
include(":features:autobrewer")

// Meteor port modules (docs/meteor/).
include(":features:autobreed")

// Meteor port modules (docs/meteor/).
include(":features:ambience")

// Meteor port modules (docs/meteor/).
include(":features:speedmine")

// Meteor port modules (docs/meteor/).
include(":features:rotation")

// Meteor port modules (docs/meteor/).
include(":features:reach")

// Meteor port modules (docs/meteor/).
include(":features:potionsaver")

// Meteor port modules (docs/meteor/).
include(":features:portals")

// Meteor port modules (docs/meteor/).
include(":features:nostatuseffects")

// Meteor port modules (docs/meteor/).
include(":features:norotate")

// Meteor port modules (docs/meteor/).
include(":features:nominingtrace")

// Meteor port modules (docs/meteor/).
include(":features:nointeract")

// Meteor port modules (docs/meteor/).
include(":features:nameprotect")

// Meteor port modules (docs/meteor/).
include(":features:multitask")

// Meteor port modules (docs/meteor/).
include(":features:middleclickextra")

// Meteor port modules (docs/meteor/).
include(":features:liquidinteract")

// Meteor port modules (docs/meteor/).
include(":features:instantrebreak")

// Meteor port modules (docs/meteor/).
include(":features:ghosthand")

// Meteor port modules (docs/meteor/).
include(":features:fastuse")

// Meteor port modules (docs/meteor/).
include(":features:fakeplayer")

// Meteor port modules (docs/meteor/).
include(":features:expthrower")

// Meteor port modules (docs/meteor/).
include(":features:chestswap")

// Meteor port modules (docs/meteor/).
include(":features:breakdelay")

// Meteor port modules (docs/meteor/).
include(":features:autotool")

// Meteor port modules (docs/meteor/).
include(":features:autorespawn")

// Meteor port modules (docs/meteor/).
include(":features:autoreplenish")

// Meteor port modules (docs/meteor/).
include(":features:automend")

// Meteor port modules (docs/meteor/).
include(":features:autogap")

// Meteor port modules (docs/meteor/).
include(":features:autofish")

// Meteor port modules (docs/meteor/).
include(":features:autoeat")

// Meteor port modules (docs/meteor/).
include(":features:autoclicker")

// Meteor port modules (docs/meteor/).
include(":features:antihunger")

// Meteor port modules (docs/meteor/).
include(":features:antiafk")

// Meteor port modules (docs/meteor/).
include(":features:airplace")

// Meteor port modules (docs/meteor/).
include(":features:freecam")

// Meteor port modules (docs/meteor/).
include(":features:popchams")

// Meteor port modules (docs/meteor/).
include(":features:wallhack")

// Meteor port modules (docs/meteor/).
include(":features:itemphysics")

// Meteor port modules (docs/meteor/).
include(":features:blur")

// Meteor port modules (docs/meteor/).
include(":features:cameratweaks")

// Meteor port modules (docs/meteor/).
include(":features:timechanger")

// Meteor port modules (docs/meteor/).
include(":features:bossstack")

// Meteor port modules (docs/meteor/).
include(":features:bettertooltips")

// Meteor port modules (docs/meteor/).
include(":features:bettertab")

// Meteor port modules (docs/meteor/).
include(":features:entityowner")

// Meteor port modules (docs/meteor/).
include(":features:handview")

// Meteor port modules (docs/meteor/).
include(":features:itemhighlight")

// Meteor port modules (docs/meteor/).
include(":features:logoutspots")

// Meteor port modules (docs/meteor/).
include(":features:lightoverlay")

// Meteor port modules (docs/meteor/).
include(":features:breakindicators")

// Meteor port modules (docs/meteor/).
include(":features:trail")

// Meteor port modules (docs/meteor/).
include(":features:breadcrumbs")

// Meteor port modules (docs/meteor/).
include(":features:trajectories")

// Meteor port modules (docs/meteor/).
include(":features:voidesp")

// Meteor port modules (docs/meteor/).
include(":features:tunnelesp")

// Meteor port modules (docs/meteor/).
include(":features:cityesp")

// Meteor port modules (docs/meteor/).
include(":features:holeesp")

// Meteor port modules (docs/meteor/).
include(":features:storageesp")

// Meteor port modules (docs/meteor/).
include(":features:xray")

// Meteor port modules (docs/meteor/).
include(":features:chams")

// Meteor port modules (docs/meteor/).
include(":features:nametags")

// Meteor port modules (docs/meteor/).
include(":features:tracers")

// Meteor port modules (docs/meteor/).
include(":features:esp")

// Meteor port modules (docs/meteor/).
include(":features:tridentboost")

// Meteor port modules (docs/meteor/).
include(":features:step")

// Meteor port modules (docs/meteor/).
include(":features:sprint")

// Meteor port modules (docs/meteor/).
include(":features:spider")

// Meteor port modules (docs/meteor/).
include(":features:sneak")

// Meteor port modules (docs/meteor/).
include(":features:slippy")

// Meteor port modules (docs/meteor/).
include(":features:scaffold")

// Meteor port modules (docs/meteor/).
include(":features:safewalk")

// Meteor port modules (docs/meteor/).
include(":features:reversestep")

// Meteor port modules (docs/meteor/).
include(":features:parkour")

// Meteor port modules (docs/meteor/).
include(":features:noslow")

// Meteor port modules (docs/meteor/).
include(":features:nofall")

// Meteor port modules (docs/meteor/).
include(":features:longjump")

// Meteor port modules (docs/meteor/).
include(":features:jesus")

// Meteor port modules (docs/meteor/).
include(":features:highjump")

// Meteor port modules (docs/meteor/).
include(":features:guimove")

// Meteor port modules (docs/meteor/).
include(":features:flight")

// Meteor port modules (docs/meteor/).
include(":features:fastclimb")

// Meteor port modules (docs/meteor/).
include(":features:entitycontrol")

// Meteor port modules (docs/meteor/).
include(":features:elytraboost")

// Meteor port modules (docs/meteor/).
include(":features:clicktp")

// Meteor port modules (docs/meteor/).
include(":features:blink")

// Meteor port modules (docs/meteor/).
include(":features:autowasp")

// Meteor port modules (docs/meteor/).
include(":features:autowalk")

// Meteor port modules (docs/meteor/).
include(":features:autojump")

// Meteor port modules (docs/meteor/).
include(":features:antivoid")

// Meteor port modules (docs/meteor/).
include(":features:anchor")

// Meteor port modules (docs/meteor/).
include(":features:airjump")

// Meteor port modules (docs/meteor/).
include(":features:autoweb")

// Meteor port modules (docs/meteor/).
include(":features:offhand")

// Meteor port modules (docs/meteor/).
include(":features:selfanvil")

// Meteor port modules (docs/meteor/).
include(":features:autoarmor")

// Meteor port modules (docs/meteor/).
include(":features:attributeswap")

// Meteor port modules (docs/meteor/).
include(":features:arrowdodge")

// Meteor port modules (docs/meteor/).
include(":features:quiver")

// Meteor port modules (docs/meteor/).
include(":features:autoanvil")

// Meteor port modules (docs/meteor/).
include(":features:anchoraura")

// Meteor port modules (docs/meteor/).
include(":features:crystalaura")

// Meteor port modules (docs/meteor/).
include(":features:aura-bed")

// Meteor port modules (docs/meteor/).
include(":features:antianchor")

// Meteor port modules (docs/meteor/).
include(":features:antibed")

// Meteor port modules (docs/meteor/).
include(":features:antianvil")

// Meteor port modules (docs/meteor/).
include(":features:burrow")

// Meteor port modules (docs/meteor/).
include(":features:holefiller")

// Meteor port modules (docs/meteor/).
include(":features:selfweb")

// Meteor port modules (docs/meteor/).
include(":features:selftrap")

// Meteor port modules (docs/meteor/).
include(":features:autotrap")

// Meteor port modules (docs/meteor/).
include(":features:autocity")

// Meteor port modules (docs/meteor/).
include(":features:autosurround")

// Meteor port modules (docs/meteor/).
include(":features:autoexp")

// Meteor port modules (docs/meteor/).
include(":features:autolog")

// Meteor port modules (docs/meteor/).
include(":features:bowspam")

// Meteor port modules (docs/meteor/).
include(":features:bowaimbot")

// Meteor port modules (docs/meteor/).
include(":features:autoweapon")

// Meteor port modules (docs/meteor/).
include(":features:autototem")

// Meteor port modules (docs/meteor/).
include(":features:criticals")

// Meteor port modules (docs/meteor/).
include(":features:velocity")

// Meteor port modules (docs/meteor/).
include(":features:aimassist")

// Meteor port modules (docs/meteor/).
include(":features:triggerbot")

// Meteor port modules (docs/meteor/).
include(":features:killaura")
