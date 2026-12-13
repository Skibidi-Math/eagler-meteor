package meteorport.features.noslow;

import incari.framework.event.Events;
import incari.framework.event.PlayerMove;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;

/**
 * NoSlow: allows you to move normally when using objects that slow you, Meteor's way.
 *
 * <p>The working half compensates the ground that slows you: while you stand on soul sand or
 * inside a honey block, the step's horizontal velocity is scaled back up by the exact factor the
 * game took off (0.4), which restores your normal pace in the same tick the slow applied.
 *
 * <p>Known gaps against Meteor 1:1: the rest of the module lives in engine hooks the facade
 * doesn't reach - using an item (no using-flag on the player, P-17), cobwebs and berry bushes and
 * the sneaking/hunger/slowness/fluid drags (block speed-factor hooks, P-16), and the web Timer
 * mode (tick-rate hook, P-13). Those settings are kept with Meteor's names and do nothing until
 * their hooks land; soul sand and honey are exact.
 */
public final class NoSlow extends MeteorModule {

    private enum WebMode {
        /** Vanilla web behaviour (needs the movement-shape hook, P-16). */
        Vanilla,
        /** Speed the game up in webs (needs the tick-rate hook, P-13). */
        Timer,
        /** Leave webs slow, like vanilla. */
        None
    }

    /** The block speed factor the game applies on soul sand and honey blocks. */
    private static final double SLOW_FACTOR = 0.4;

    private final BooleanSetting soulSand =
            settings().bool("soul-sand", "Soul sand", true).describedAs("Restores your speed on soul sand.");
    private final BooleanSetting honeyBlock =
            settings().bool("honey-block", "Honey block", true).describedAs("Restores your speed inside honey blocks.");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting items = settings()
            .bool("items", "Items", true)
            .describedAs("Removes the using-item slowdown (needs the using flag, P-17).");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final ChoiceSetting<WebMode> web = settings()
            .choice("web", "Web", WebMode.values(), WebMode.Vanilla, value -> switch (value) {
                case Vanilla -> "Vanilla";
                case Timer -> "Timer";
                case None -> "None";
            });

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting slimeBlock = settings()
            .bool("slime-block", "Slime block", true)
            .describedAs("Keeps slime blocks bouncy (needs the landing hook, P-16).");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting berryBush = settings()
            .bool("berry-bush", "Berry bush", true)
            .describedAs("Restores your speed in berry bushes (needs the movement-shape hook, P-16).");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting sneaking = settings()
            .bool("sneaking", "Sneaking", false)
            .describedAs("Removes the sneaking slowdown (needs the movement-shape hook, P-16).");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting hunger = settings()
            .bool("hunger", "Hunger", false)
            .describedAs("Removes the hungry slowdown (needs the movement-shape hook, P-16).");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting slowness = settings()
            .bool("slowness", "Slowness", false)
            .describedAs("Removes the slowness effect slowdown (needs effect access, P-17).");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting fluidDrag = settings()
            .bool("fluid-drag", "Fluid drag", false)
            .describedAs("Removes the fluid drag (needs the movement-shape hook, P-16).");

    public NoSlow() {
        super(
                "no-slow",
                "No Slow",
                "Allows you to move normally when using objects that will slow you.",
                MeteorCategory.MOVEMENT);
        on(Events.MOVE, this::onMove);
    }

    private void onMove(PlayerMove move) {
        if (!move.onGround() || (!soulSand.get() && !honeyBlock.get())) {
            return;
        }
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || world == null || self.dead()) {
            return;
        }

        String below = world.block(self.x(), self.y() - 0.1, self.z()).id();
        String inside = world.block(self.x(), self.y(), self.z()).id();
        boolean slowed = (soulSand.get() && below.equals("minecraft:soul_sand"))
                || (honeyBlock.get()
                        && (inside.equals("minecraft:honey_block") || below.equals("minecraft:honey_block")));
        if (!slowed) {
            return;
        }
        move.setX(move.x() / SLOW_FACTOR);
        move.setZ(move.z() / SLOW_FACTOR);
    }
}
