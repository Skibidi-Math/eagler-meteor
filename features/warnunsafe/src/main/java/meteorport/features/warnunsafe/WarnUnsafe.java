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
 * <p>The mod checks its own list (VanillaFly, InvDrop, NoFall) plus anything its Meteor compat
 * counts, and shows a warning screen before connecting with a Connect Anyway. The port checks the
 * same list &mdash; Vanilla Fly, Drop All, No Fall &mdash; plus any port module in the Combat
 * family (the compat half's stand-in: kill aura and friends are the flags servers watch for), and
 * warns on join, naming what's on. Nothing blocks: the mod's Connect Anyway is this warning's
 * yes.
 */
public final class WarnUnsafe extends MeteorModule {

    /** The mod's own unsafe list, as the port's module ids (No Fall's id is the game's hyphenated one). */
    static final List<String> UNSAFE_IDS = List.of("vanillafly", "dropall", "no-fall");

    /** On as the mod ships it, until a profile says otherwise. */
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

    /** The enabled modules the warning names: the mod's list, plus the Combat family. */
    List<String> enabledUnsafe(ModuleSystem system) {
        List<String> names = new ArrayList<>();
        for (var module : system.modules()) {
            if (!module.isEnabled() || module.isAlwaysOn()) {
                continue;
            }
            if (UNSAFE_IDS.contains(module.id())
                    || (module.isMeteorPort() && module.category() == incari.framework.Category.COMBAT)) {
                names.add(module.name());
            }
        }
        return names;
    }
}
