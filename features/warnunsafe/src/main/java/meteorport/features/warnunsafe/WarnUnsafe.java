package meteorport.features.warnunsafe;

import incari.framework.ModuleSystem;
import incari.framework.event.Events;
import incari.framework.event.JoinListener;
import java.util.ArrayList;
import java.util.List;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;

/**
 * Warn Unsafe Mods: warns you when joining a server if you have unsafe modules enabled,
 * DupersUnited's WarnUnsafeMods.
 *
 * <p>The mod checks its own list (VanillaFly, InvDrop, NoFall) plus its Meteor compat: every
 * Meteor module in the Combat or Movement family, and a named list of Player and World ones
 * (air-place, anti-hunger, &hellip; vein-miner). The port checks the same list, the Combat and
 * Movement families, and the same named Player/World modules where the port carries them, and
 * warns on join, naming what's on. Nothing blocks: the mod's Connect Anyway is this warning's
 * yes.
 */
public final class WarnUnsafe extends MeteorModule {

    /** The mod's own unsafe list, as the port's module ids (No Fall's id is the game's hyphenated one). */
    static final List<String> UNSAFE_IDS = List.of("vanillafly", "dropall", "no-fall");

    /**
     * The mod's Meteor compat, its named Player modules (the port's ids where it carries them:
     * the mod's air-place is the port's airplace, and so on).
     */
    static final List<String> UNSAFE_PLAYER_IDS = List.of(
            "airplace",
            "antihunger",
            "autofish",
            "fastuse",
            "ghosthand",
            "instantrebreak",
            "liquidinteract",
            "multitask",
            "nointeract",
            "nominingtrace",
            "reach",
            "speedmine");

    /** The mod's Meteor compat, its named World modules (the port's ids). */
    static final List<String> UNSAFE_WORLD_IDS = List.of(
            "autobreed",
            "autobrewer",
            "automount",
            "autonametag",
            "autoshearer",
            "autosmelter",
            "collisions",
            "excavator",
            "flamethrower",
            "highwaybuilder",
            "infinityminer",
            "liquidfiller",
            "nuker",
            "packetmine",
            "spawnproofer",
            "timer",
            "veinminer");

    public WarnUnsafe() {
        super(
                "warnunsafe",
                "Warn Unsafe Mods",
                "Warns you when joining a server if you have unsafe modules enabled.",
                MeteorCategory.MISC);
        on(Events.JOIN, (JoinListener) this::onJoin);
    }

    private void onJoin(String server) {
        MeteorGame game = meteor();
        ModuleSystem system = system();
        if (game == null || system == null) {
            return;
        }
        List<String> unsafe = enabledUnsafe(system);
        if (unsafe.isEmpty()) {
            return;
        }
        game.chatLine("WarnUnsafe", "Unsafe modules are on: " + String.join(", ", unsafe) + ".", true);
        game.chatLine("WarnUnsafe", "Servers can flag these. Turn them off if you're not sure.");
    }

    /**
     * The enabled modules the warning names: the mod's list, the Combat and Movement families,
     * and the mod's named Player/World modules.
     */
    List<String> enabledUnsafe(ModuleSystem system) {
        List<String> names = new ArrayList<>();
        for (var module : system.modules()) {
            if (!module.isEnabled() || module.isAlwaysOn()) {
                continue;
            }
            boolean family = module.isMeteorPort()
                    && (module.category() == incari.framework.Category.COMBAT
                            || module.category() == incari.framework.Category.MOVEMENT);
            if (UNSAFE_IDS.contains(module.id()) || family || namedUnsafe(module.id())) {
                names.add(module.name());
            }
        }
        return names;
    }

    /** Whether the id is on the mod's named Player or World lists. */
    static boolean namedUnsafe(String id) {
        return UNSAFE_PLAYER_IDS.contains(id) || UNSAFE_WORLD_IDS.contains(id);
    }
}
