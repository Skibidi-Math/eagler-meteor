package meteorport.features.fakeplayer;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import incari.framework.setting.StringSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * FakePlayer: spawns client-side fake players for testing usages.
 *
 * <p>Meteor builds a client-side player entity from your session's profile and adds it to the
 * world locally: perfect for testing auras, hitboxes and rendering without a second account. The
 * port's facade can't add entities to the world yet (docs/meteor/PATCHES.md, P-18 entity
 * spawning), so the module ships its settings and a Spawn action that reports the gap instead of
 * pretending.
 *
 * <p>The settings are kept for the day the hook lands: the name, whether to copy your inventory
 * onto the fake player, and its starting health.
 */
public final class FakePlayer extends MeteorModule {

    private final StringSetting name = settings()
            .add(new StringSetting("name", "Name", "seasnail8169"))
            .describedAs("The name of the fake player.");
    private final BooleanSetting copyInv = settings()
            .bool("copy-inv", "Copy inventory", true)
            .describedAs("Copies your inventory to the fake player.");
    private final IntSetting health =
            settings().integer("health", "Health", 1, 100, 20).describedAs("The fake player's default health.");

    public FakePlayer() {
        super(
                "fakeplayer",
                "Fake Player",
                "Spawns a client-side fake player for testing usages.",
                MeteorCategory.PLAYER);
        settings().action("spawn", "Spawn", "Spawn", this::trySpawn);
    }

    private void trySpawn() {
        error("Fake players need the entity-spawning hook (docs/meteor/PATCHES.md, P-18); nothing"
                + " was spawned for '" + name.get() + "' (copy inventory: " + copyInv.get()
                + ", health: " + health.get() + ").");
    }
}
