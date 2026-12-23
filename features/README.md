# features

One client module per folder, each a `Module` built on `:framework` (ADR 0046). Every module but
Theme (always on) also has a **toggle key** setting, unbound by default, not repeated in each
README. How to write and add one: [`AGENTS.md`](AGENTS.md). **Rust** says whether the experimental
Rust build has it (ADR 0068, 0069): its settings and HUD are the Rust client's own
([`rust/mods/incari`](../rust/README.md)), its behaviour a mod in `rust/mods`.

| Module | Category | What it does | Rust |
| --- | --- | --- | --- |
| [Active Modules](activemodules/README.md) | HUD | Lists the modules you have on. | Not yet |
| [Aim Assist](aimassist/README.md) | Combat | Helps your aim toward the nearest target. | Not yet |
| [airjump](airjump/README.md) | Movement | Lets you jump in mid-air. | Not yet |
| [Air Place](airplace/README.md) | Player | Lets you place blocks in the air. | Not yet |
| [Ambience](ambience/README.md) | World | Changes the sky and weather you see. | Not yet |
| [Anchor](anchor/README.md) | Movement | Stops your motion when you stop moving. | Not yet |
| [Anchor Aura](anchoraura/README.md) | Combat | Places and breaks respawn anchors to damage targets. | Not yet |
| [Anti AFK](antiafk/README.md) | Player | Moves you slightly so the server never idles you. | Not yet |
| [antianchor](antianchor/README.md) | Combat | Protects you from respawn anchors exploding. | Not yet |
| [antianvil](antianvil/README.md) | Combat | Prevents anvils placed above you from landing. | Not yet |
| [antibed](antibed/README.md) | Combat | Protects you from beds exploding in your dimension. | Not yet |
| [Anti Hunger](antihunger/README.md) | Player | Tricks the server into draining hunger slower. | Not yet |
| [Anti Packet Kick](antipacketkick/README.md) | Packet | Stops huge packets from kicking you. | Not yet |
| [antivoid](antivoid/README.md) | Movement | Stops you from falling into the void. | Not yet |
| [Armor & Potion View](armorpotionview/README.md) | HUD | Armor durability and active effects | Ported |
| [arrowdodge](arrowdodge/README.md) | Combat | Steps aside when a projectile is about to hit. | Not yet |
| [Attribute Swap](attributeswap/README.md) | Combat | Swaps your gear to the strongest set for the fight. | Not yet |
| [Bed Aura](aura-bed/README.md) | Combat | Places and breaks beds to damage targets. | Not yet |
| [autoanvil](autoanvil/README.md) | Combat | Drops anvils on targets. | Not yet |
| [Auto Armor](autoarmor/README.md) | Combat | Equips your best armor pieces. | Not yet |
| [Auto Breed](autobreed/README.md) | World | Feeds nearby animals to breed them. | Not yet |
| [Auto Brewer](autobrewer/README.md) | World | Brews potions for you. | Not yet |
| [autocity](autocity/README.md) | Combat | Breaks the blocks around a trapped target. | Not yet |
| [Auto Clicker](autoclicker/README.md) | Player | Clicks for you at a set rate. | Not yet |
| [Auto Eat](autoeat/README.md) | Player | Eats for you when you get hungry. | Not yet |
| [Auto EXP](autoexp/README.md) | Combat | Repairs your armor with experience bottles. | Not yet |
| [Auto Fish](autofish/README.md) | Player | Fishes for you. | Not yet |
| [Auto Gap](autogap/README.md) | Player | Eats golden apples when your health drops. | Not yet |
| [autojump](autojump/README.md) | Movement | Jumps for you while you walk. | Not yet |
| [Auto Log](autolog/README.md) | Combat | Disconnects when your health drops too low. | Not yet |
| [Auto Login](autologin/README.md) | Misc | Registers and logs you in on auth servers by itself. | Not yet |
| [Auto Mend](automend/README.md) | Player | Mends your armor with experience for you. | Not yet |
| [Auto Mount](automount/README.md) | World | Mounts and dismounts entities for you. | Not yet |
| [Auto Nametag](autonametag/README.md) | World | Names animals with name tags for you. | Not yet |
| [Auto Reconnect](autoreconnect/README.md) | Misc | Rejoins the server after a disconnect. | Not yet |
| [Auto Replenish](autoreplenish/README.md) | Player | Restocks your hotbar from your inventory. | Not yet |
| [Auto Respawn](autorespawn/README.md) | Player | Respawns you at once after death. | Not yet |
| [Auto Shearer](autoshearer/README.md) | World | Shears sheep for you. | Not yet |
| [Auto Sign](autosign/README.md) | World | Fills signs with your text for you. | Not yet |
| [Auto Smelter](autosmelter/README.md) | World | Feeds furnaces for you. | Not yet |
| [autosurround](autosurround/README.md) | Combat | Places blocks around you to take less blast damage. | Not yet |
| [Auto Tool](autotool/README.md) | Player | Swaps to the best tool for the block you break. | Not yet |
| [Auto Totem](autototem/README.md) | Combat | Keeps a totem of undying in your offhand. | Not yet |
| [autotrap](autotrap/README.md) | Combat | Traps targets in blocks. | Not yet |
| [autowalk](autowalk/README.md) | Movement | Walks forward for you. | Not yet |
| [autowasp](autowasp/README.md) | Movement | Boosts your elytra when it dips. | Not yet |
| [Auto Weapon](autoweapon/README.md) | Combat | Swaps to your best weapon before a hit. | Not yet |
| [autoweb](autoweb/README.md) | Combat | Places cobwebs at targets' feet. | Not yet |
| [Any Sign](anysign/README.md) | Packet | Lets any text onto a sign (waits on the sign-screen hook). | Not yet |
| [Block ESP](blockesp/README.md) | Visual | Marks the blocks you choose through walls. | Not yet |
| [Brand Spoof](brandspoof/README.md) | Utility | Spoofs the client brand as vanilla (waits on the handshake hook). | Not yet |
| [Chat Stacker](chatstacker/README.md) | Utility | Stacks repeated chat lines into one. | Not yet |
| [Delay Packets](delaypackets/README.md) | Packet | Holds the container packets back until you resume. | Not yet |
| [HUD](enabledmodules/README.md) | HUD | Lists your enabled modules. | Not yet |
| [Hide Players](hideplayers/README.md) | Visual | Hides other players (waits on the render hook). | Not yet |
| [Macro GUI](macrogui/README.md) | Packet | Records what you do inside a GUI and replays it. | Not yet |
| [Name Changer](namechanger/README.md) | Visual | Shows the nickname where chat names you. | Not yet |
| [No Texture Rotations](notexturerotations/README.md) | Visual | Rebuilds the terrain meshes so texture rotations re-evaluate. | Not yet |
| [Propaganda](propaganda/README.md) | Utility | The joke: ads appear on your screen every thirty seconds. | Not yet |
| [Rp Bypass](rpbypass/README.md) | Utility | Auto-accepts server resource packs (waits on the handshake hook). | Not yet |
| [Server Alerts](serveralerts/README.md) | Utility | Warns on join when the server is on DupersUnited's hall of shame. | Not yet |
| [Vanilla Fly](vanillafly/README.md) | Movement | Fly, the way the dupers mod ships it. | Not yet |
| [Warn Unsafe Mods](warnunsafe/README.md) | Utility | Warns on join when your unsafe modules are on. | Not yet |
| [Watermark](watermark/README.md) | HUD | One line of text on your HUD. | Not yet |
| [Better Beacons](betterbeacons/README.md) | Misc | Shows beacons' effects without standing in them. | Not yet |
| [Better Chat](betterchat/README.md) | Misc | Makes chat read and filter better. | Not yet |
| [bettertab](bettertab/README.md) | Visual | Makes the player list read better. | Not yet |
| [bettertooltips](bettertooltips/README.md) | Visual | Shows extra details in item tooltips. | Not yet |
| [Blink](blink/README.md) | Packet | Holds your packets and sends them at once later. | Not yet |
| [Block Outline](blockoutline/README.md) | Visual | Your own block outline colour and width | Ported |
| [Blur](blur/README.md) | Visual | Blurs the world behind screens. | Not yet |
| [Book Bot](bookbot/README.md) | Misc | Writes books for you. | Not yet |
| [bossstack](bossstack/README.md) | Visual | Stacks boss bars smaller. | Not yet |
| [Bow Aimbot](bowaimbot/README.md) | Combat | Aims your bow or trident at a target. | Not yet |
| [bowspam](bowspam/README.md) | Combat | Fires your bow continuously. | Not yet |
| [Breadcrumbs](breadcrumbs/README.md) | Visual | Draws the path you have walked. | Not yet |
| [Break Delay](breakdelay/README.md) | Player | Controls the delay between block breaks. | Not yet |
| [breakindicators](breakindicators/README.md) | Visual | Shows how far blocks are broken. | Not yet |
| [Build Height](buildheight/README.md) | World | Lets you place above the build height limit. | Not yet |
| [Burrow](burrow/README.md) | Combat | Places a block inside your own hitbox. | Not yet |
| [cameratweaks](cameratweaks/README.md) | Visual | Controls your camera's distance and clipping. | Not yet |
| [Chams](chams/README.md) | Visual | Draws entities through walls in your color. | Not yet |
| [Chest Swap](chestswap/README.md) | Player | Swaps your chestplate for an elytra and back. | Not yet |
| [cityesp](cityesp/README.md) | Visual | Draws boxes on the blocks holding targets up. | Not yet |
| [Clear Chat](clearchat/README.md) | HUD | No dark box behind chat | Ported |
| [clicktp](clicktp/README.md) | Movement | Teleports to where you middle-click. | Not yet |
| [Click Slot](clickslot/README.md) | Packet | Clicks one container slot over and over, with a delay. | Not yet |
| [Collisions](collisions/README.md) | World | Changes what blocks collide with you. | Not yet |
| [Combat HUD](combathud/README.md) | HUD | Shows who you're fighting and their health. | Not yet |
| [Command Host](commandhost/README.md) | Misc | Handles the port's chat commands. | Not yet |
| [Compass HUD](compasshud/README.md) | HUD | Shows the direction you face as a compass strip. | Not yet |
| [Cooldown Indicator](cooldownindicator/README.md) | Combat | Attack cooldown as a bar, ring or percentage | Ported |
| [Coordinates](coordinates/README.md) | HUD | Position, facing, biome, other-dimension spot | Ported |
| [CPS](cps/README.md) | HUD | Clicks per second | Ported |
| [Criticals](criticals/README.md) | Combat | Makes your hits land as criticals. | Not yet |
| [Crosshair Editor](crosshair/README.md) | Visual | A crosshair of your own design | Ported |
| [crystalaura](crystalaura/README.md) | Combat | Places and breaks end crystals to damage targets. | Not yet |
| [Custom Scoreboard](customscoreboard/README.md) | HUD | Place and scale the server's sidebar | Ported |
| [Custom Sky](customsky/README.md) | Visual | Resource packs' skies, OptiFine's format | Ported |
| [Discord Presence](discordpresence/README.md) | Misc | Shows what you're doing in Discord. | Not yet |
| [Drop All](dropall/README.md) | Player | Drops every item in your inventory, one slot at a time. | Not yet |
| [Ender Chest Farmer](echestfarmer/README.md) | World | Farms ender chests for you. | Not yet |
| [elytraboost](elytraboost/README.md) | Movement | Fires firework rockets as you fly. | Not yet |
| [Enderman Look](endermanlook/README.md) | World | Stops endermen from getting angry at your view. | Not yet |
| [entitycontrol](entitycontrol/README.md) | Movement | Controls mounts better. | Not yet |
| [entityowner](entityowner/README.md) | Visual | Shows who owns the entity you look at. | Not yet |
| [ESP](esp/README.md) | Visual | Draws boxes around the entities you choose. | Not yet |
| [Excavator](excavator/README.md) | World | Breaks an area of blocks for you. | Not yet |
| [EXP Thrower](expthrower/README.md) | Player | Throws experience bottles for you. | Not yet |
| [Fake Player](fakeplayer/README.md) | Player | Spawns a test dummy to practice on. | Not yet |
| [Firewall](firewall/README.md) | Packet | Rules for the packets you send: allow, drop, delay, log. | Not yet |
| [fastclimb](fastclimb/README.md) | Movement | Climbs ladders and vines faster. | Not yet |
| [Fast Crystal](fastcrystal/README.md) | Combat | Crystals and anchors gone as you break them, not a ping later | Ported |
| [Fast Use](fastuse/README.md) | Player | Uses items faster. | Not yet |
| [Flamethrower](flamethrower/README.md) | World | Sets mobs on fire for you. | Not yet |
| [Flight](flight/README.md) | Movement | Lets you fly. | Not yet |
| [FPS Display](fpsdisplay/README.md) | HUD | Frames per second | Ported |
| [Freecam](freecam/README.md) | Visual | Lets your camera leave your body. | Not yet |
| [Freelook](freelook/README.md) | Visual | Look around without turning | Ported |
| [Fullbright](fullbright/README.md) | Visual | Caves and nights as light as day | Ported |
| [Ghost Hand](ghosthand/README.md) | Player | Lets you reach blocks behind other blocks. | Not yet |
| [Enchant Glint](glintcolor/README.md) | Visual | Enchantment shimmer in your colour | Ported |
| [guimove](guimove/README.md) | Movement | Lets you walk while screens are open. | Not yet |
| [handview](handview/README.md) | Visual | Shows your offhand item in your main view. | Not yet |
| [highjump](highjump/README.md) | Movement | Makes your jumps higher. | Not yet |
| [Highway Builder](highwaybuilder/README.md) | World | Builds travel highways for you. | Not yet |
| [Hitboxes](hitboxes/README.md) | Combat | Entities' hitboxes in your color | Ported |
| [Hit Color](hitcolor/README.md) | Visual | Hurt flash in your colour | Ported |
| [Hit & Kill Effects](hiteffects/README.md) | Combat | Particles on hits and kills | Ported |
| [holeesp](holeesp/README.md) | Visual | Draws boxes around blast-proof holes. | Not yet |
| [holefiller](holefiller/README.md) | Combat | Fills the holes players stand in. | Not yet |
| [Hole HUD](holehud/README.md) | HUD | Shows whether you stand in a blast-proof hole. | Not yet |
| [Infinity Miner](infinityminer/README.md) | World | Mines a loop of blocks for you forever. | Not yet |
| [Instant Rebreak](instantrebreak/README.md) | Player | Re-breaks blocks the tick they return. | Not yet |
| [Inventory HUD](inventoryhud/README.md) | HUD | Shows your inventory on screen. | Not yet |
| [Inventory Tweaks](inventorytweaks/README.md) | Misc | Keeps your inventory tidy for you. | Not yet |
| [itemhighlight](itemhighlight/README.md) | Visual | Highlights dropped items you pick up. | Not yet |
| [Item HUD](itemhud/README.md) | HUD | Shows your held item's count and durability. | Not yet |
| [itemphysics](itemphysics/README.md) | Visual | Drops items that tumble like physics objects. | Not yet |
| [Jesus](jesus/README.md) | Movement | Walks on water and lava. | Not yet |
| [Keystrokes](keystrokes/README.md) | HUD | Keys and mouse buttons, lit while held | Ported |
| [Kill Aura](killaura/README.md) | Combat | Attacks the entities around you. | Not yet |
| [Lag Notifier](lagnotifier/README.md) | HUD | Tells you when the server stops sending. | Not yet |
| [lightoverlay](lightoverlay/README.md) | Visual | Marks blocks where monsters can spawn. | Not yet |
| [Liquid Filler](liquidfiller/README.md) | World | Fills nearby liquids with blocks. | Not yet |
| [Liquid Interact](liquidinteract/README.md) | Player | Lets you place blocks on liquids. | Not yet |
| [logoutspots](logoutspots/README.md) | Visual | Marks where players logged out. | Not yet |
| [longjump](longjump/README.md) | Movement | Makes your jumps carry you farther. | Not yet |
| [Low Fire](lowfire/README.md) | Visual | Fire overlay drawn lower | Ported |
| [Low Shield](lowshield/README.md) | Visual | Shield drawn lower | Ported |
| [Message Aura](messageaura/README.md) | Misc | Sends a message to everyone near you. | Not yet |
| [Middle Click Extra](middleclickextra/README.md) | Player | Middle click picks blocks or copies names. | Not yet |
| [Minimap](minimap/README.md) | HUD | Live map, world map, remembered exploration | Ported |
| [Module Infos](moduleinfos/README.md) | HUD | Shows what some modules are doing right now. | Not yet |
| [Motion Blur](motionblur/README.md) | Visual | The world blurred as you turn and move | Ported |
| [Multitask](multitask/README.md) | Player | Lets you mine and eat at once. | Not yet |
| [Name Protect](nameprotect/README.md) | Player | Hides your name on your own screen. | Not yet |
| [Nametags](nametags/README.md) | Visual | Shows richer name tags above entities. | Not yet |
| [nofall](nofall/README.md) | Movement | You take no fall damage. | Not yet |
| [No Fog](nofog/README.md) | Visual | No fog in the air or sky, no fade at the edge | Ported |
| [No Ghost Blocks](noghostblocks/README.md) | World | Removes blocks the server refused to break. | Not yet |
| [No Hurt Cam](nohurtcam/README.md) | Visual | No camera tilt when hurt | Ported |
| [No Interact](nointeract/README.md) | Player | Stops you from touching blocks you choose. | Not yet |
| [No Mining Trace](nominingtrace/README.md) | Player | Stops servers from seeing your block picks. | Not yet |
| [No Render](norender/README.md) | Visual | Hide items on the ground, XP orbs, particles | Ported |
| [No Rotate](norotate/README.md) | Player | Rejects the server's forced rotations. | Not yet |
| [noslow](noslow/README.md) | Movement | Using items no longer slows you. | Not yet |
| [No Status Effects](nostatuseffects/README.md) | Player | Hides status effect overlays. | Not yet |
| [Notebot](notebot/README.md) | Misc | Plays songs on note blocks. | Not yet |
| [Notifier](notifier/README.md) | Misc | Tells you when things happen. | Not yet |
| [Nuker](nuker/README.md) | World | Breaks every block around you. | Not yet |
| [Offhand](offhand/README.md) | Combat | Allows you to hold specified items in your offhand. | Not yet |
| [1.7 Animations](oldanimations/README.md) | Visual | 1.7's block-hit swing and first-person poses | Ported |
| [Old Textures](oldtextures/README.md) | Visual | Programmer Art on and off | Ported |
| [Packet Canceller](packetcanceller/README.md) | Packet | Drops the packets you choose. | Not yet |
| [Packet Logger](packetlogger/README.md) | Packet | Logs the packets you choose. | Not yet |
| [Packet Mine](packetmine/README.md) | Packet | Breaks a chosen block with packets. | Not yet |
| [Pay All](payall/README.md) | Packet | Scans the online players and pays each of them. | Not yet |
| [Parkour](parkour/README.md) | Movement | Jumps at the edge of blocks for you. | Not yet |
| [Player Model](playermodel/README.md) | HUD | Draws your player model on screen. | Not yet |
| [Player Radar](playerradar/README.md) | HUD | Shows nearby players as a list with distances. | Not yet |
| [popchams](popchams/README.md) | Visual | Draws a burst where totems pop. | Not yet |
| [Portals](portals/README.md) | Player | Lets you stay in control inside portals. | Not yet |
| [Potion Saver](potionsaver/README.md) | Player | Freezes your potion timers while you stand still. | Not yet |
| [Potion Timers](potiontimers/README.md) | HUD | Shows your potion timers. | Not yet |
| [Quiver](quiver/README.md) | Combat | Moves arrows into your offhand before a bow shot. | Not yet |
| [Reach](reach/README.md) | Player | Extends how far you can reach. | Not yet |
| [Reach Display](reachdisplay/README.md) | Combat | Your last hit's reach | Ported |
| [Replay](replay/README.md) | Utility | Record what you play, watch it from any angle, fly camera paths | Not yet |
| [reversestep](reversestep/README.md) | Movement | Lets you step down whole blocks instantly. | Not yet |
| [Rotation](rotation/README.md) | Player | Sends fake rotations to the server. | Not yet |
| [safewalk](safewalk/README.md) | Movement | Stops you from walking off edges. | Not yet |
| [Saturation](saturation/README.md) | HUD | Saturation shown on the hunger bar | Ported |
| [Scaffold](scaffold/README.md) | Movement | Places blocks under you as you walk. | Not yet |
| [Schematics](schematics/README.md) | Utility | Ghost blocks of a schematic to build by | Ported |
| [Self Anvil](selfanvil/README.md) | Combat | Places an anvil on you to keep players out of your hole. | Not yet |
| [selftrap](selftrap/README.md) | Combat | Traps yourself in blocks. | Not yet |
| [selfweb](selfweb/README.md) | Combat | Places a cobweb at your feet. | Not yet |
| [Server Spoof](serverspoof/README.md) | Misc | Spoofs what the server learns about your client. | Not yet |
| [Shield & Totem HUD](shieldtotem/README.md) | HUD | Shield durability and totem count | Ported |
| [Shift Drag](shiftdrag/README.md) | Utility | Shift-drag across slots to move each stack | Ported |
| [Short Items](shortitems/README.md) | Visual | Smaller first-person held items | Ported |
| [Shulker Tooltips](shulkertooltips/README.md) | Utility | Shulker contents as a grid | Ported |
| [Slippy](slippy/README.md) | Movement | Makes the ground slippery like ice. | Not yet |
| [Sneak](sneak/README.md) | Movement | Sneaks for you without slowing your keys. | Not yet |
| [Sound Blocker](soundblocker/README.md) | Misc | Mutes the sounds you choose. | Not yet |
| [Spam](spam/README.md) | Misc | Sends messages over and over. | Not yet |
| [Spawn Proofer](spawnproofer/README.md) | World | Lights up blocks where monsters can spawn. | Not yet |
| [Speed Mine](speedmine/README.md) | Player | Mines blocks faster. | Not yet |
| [Spider](spider/README.md) | Movement | Lets you climb walls like a spider. | Not yet |
| [Sprint](sprint/README.md) | Movement | Sprints for you. | Not yet |
| [Stash Finder](stashfinder/README.md) | World | Finds and remembers storage blocks. | Not yet |
| [Step](step/README.md) | Movement | Lets you step up whole blocks instantly. | Not yet |
| [storageesp](storageesp/README.md) | Visual | Draws boxes around storage blocks. | Not yet |
| [Text HUD](texthud/README.md) | HUD | Shows lines of text you write with live values. | Not yet |
| [Theme Editor](theme/README.md) | Visual | Client colours and font (always on) | Ported |
| [timechanger](timechanger/README.md) | Visual | Changes the time of day you see. | Not yet |
| [TPS Counter](tpscounter/README.md) | HUD | Estimates the server's TPS on your HUD. | Not yet |
| [Timer](timer/README.md) | World | Speeds up or slows down the game's clock. | Not yet |
| [Toggle Sprint](togglesprint/README.md) | Movement | Latch sprint and sneak | Ported |
| [Tracers](tracers/README.md) | Visual | Draws lines to the entities you choose. | Not yet |
| [Trail](trail/README.md) | Visual | Draws a line behind your projectiles. | Not yet |
| [Trajectories](trajectories/README.md) | Visual | Predicts thrown projectiles' paths. | Not yet |
| [tridentboost](tridentboost/README.md) | Movement | Riptide tridents boost you without water. | Not yet |
| [Trigger Bot](triggerbot/README.md) | Combat | Attacks whatever your crosshair is over. | Not yet |
| [tunnelesp](tunnelesp/README.md) | Visual | Draws boxes around 1x2 tunnels. | Not yet |
| [Vein Miner](veinminer/README.md) | World | Breaks whole veins of ore for you. | Not yet |
| [Velocity](velocity/README.md) | Combat | Controls how much knockback pushes you. | Not yet |
| [voidesp](voidesp/README.md) | Visual | Draws boxes under holes that drop into the void. | Not yet |
| [Wall Hack](wallhack/README.md) | Visual | Makes the blocks you choose translucent. | Not yet |
| [Waypoints](waypoints/README.md) | Utility | Marked places over the world | Ported |
| [Weather Changer](weatherchanger/README.md) | Visual | Your own weather and time of day | Ported |
| [Xray](xray/README.md) | Visual | Shows ores through the world. | Not yet |
| [Zoom](zoom/README.md) | Visual | Hold C to zoom in, as OptiFine's | Ported |
