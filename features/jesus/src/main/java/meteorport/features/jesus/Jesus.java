package meteorport.features.jesus;

import incari.framework.event.Events;
import incari.framework.event.MovementInput;
import incari.framework.event.PlayerMove;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;

/**
 * Jesus: walk on liquids like Jesus, Meteor's way.
 *
 * <p>With a water or lava mode of Solid, the module keeps your feet at the liquid surface: while
 * you touch the liquid, every step's downward velocity is lifted to the surface pace, and for a
 * moment after you leave it the same lift holds while the block below you is still liquid, so you
 * glide across instead of sinking in. Sneaking or falling deeper than the dip height lets you
 * through on purpose, per Meteor's dip options.
 *
 * <p>Known gaps against Meteor 1:1: Meteor makes the liquid blocks solid through collision-shape
 * hooks (PATCHES, P-16) and spoofs the on-ground status for NCP (P-09) - the port floats you at
 * the surface instead, which the server can still see as swimming. The dip-if-burning and
 * dip-if-fire-resistant checks need status flags and effects the facade doesn't expose (P-17),
 * powder snow needs the collision hook, and the NCP bypass settings are inert until P-09.
 */
public final class Jesus extends MeteorModule {

    private enum Mode {
        /** Walk on top of the liquid. */
        Solid,
        /** Treat the liquid like vanilla. */
        Ignore
    }

    private final ChoiceSetting<Mode> waterMode = settings()
            .choice("water-mode", "Water mode", Mode.values(), Mode.Solid, value -> switch (value) {
                case Solid -> "Solid";
                case Ignore -> "Ignore";
            });
    private final BooleanSetting dipOnSneakWater = settings()
            .bool("dip-on-sneak-water", "Water dip on sneak", true)
            .describedAs("Lets you go into the water when your sneak key is held.");
    private final BooleanSetting dipOnFallWater = settings()
            .bool("dip-on-fall-water", "Water dip on fall", true)
            .describedAs("Lets you go into the water when you fall over a certain height.");
    private final IntSetting dipFallHeightWater =
            settings().integer("dip-fall-height-water", "Water dip fall height", 1, 255, 4);
    private final ChoiceSetting<Mode> lavaMode = settings()
            .choice("lava-mode", "Lava mode", Mode.values(), Mode.Solid, value -> switch (value) {
                case Solid -> "Solid";
                case Ignore -> "Ignore";
            });
    private final BooleanSetting dipOnSneakLava = settings()
            .bool("dip-on-sneak-lava", "Lava dip on sneak", true)
            .describedAs("Lets you go into the lava when your sneak key is held.");
    private final BooleanSetting dipOnFallLava = settings()
            .bool("dip-on-fall-lava", "Lava dip on fall", true)
            .describedAs("Lets you go into the lava when you fall over a certain height.");
    private final IntSetting dipFallHeightLava =
            settings().integer("dip-fall-height-lava", "Lava dip fall height", 1, 255, 4);

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting powderSnow = settings()
            .bool("powder-snow", "Powder snow", true)
            .describedAs("Walk on powder snow (needs the collision-shape hook, P-16).");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting ncpBypass = settings()
            .bool("ncp-bypass", "NCP bypass", false)
            .describedAs("Applies the NCP on-ground spoof (needs the packet hook, P-09).");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting slowDown = settings()
            .bool("slow-down", "Slow down", false)
            .describedAs("Slows you at the end of a swim, part of the NCP bypass (needs P-09).");

    /** The surface pace, per tick: enough lift to keep the feet riding the top of the liquid. */
    private static final double SURFACE_LIFT = 0.11;
    /** Ticks the surface hold keeps lifting after the liquid lets go of you. */
    private static final int SURFACE_HOLD_TICKS = 10;

    private boolean sneakHeld;
    private int sinceLiquid;
    private boolean wasInLiquid;

    public Jesus() {
        super("jesus", "Jesus", "Walk on liquids like Jesus.", MeteorCategory.MOVEMENT);
        on(Events.MOVE, this::onMove);
        on(Events.MOVEMENT, this::onMovementInput);
    }

    @Override
    protected void onEnable() {
        sinceLiquid = SURFACE_HOLD_TICKS;
        wasInLiquid = false;
    }

    private void onMovementInput(MovementInput input) {
        sneakHeld = input.sneak();
    }

    private void onMove(PlayerMove move) {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || world == null || self.dead() || "spectator".equals(self.gameMode())) {
            return;
        }

        boolean waterSolid = waterMode.get() == Mode.Solid
                && !sneakBlocked(self, dipOnSneakWater.get(), dipOnFallWater.get(), dipFallHeightWater.get());
        boolean lavaSolid = lavaMode.get() == Mode.Solid
                && !sneakBlocked(self, dipOnSneakLava.get(), dipOnFallLava.get(), dipFallHeightLava.get());

        boolean inWater = self.touchingWater();
        boolean inLava = self.touchingLava();
        if ((inWater && waterSolid) || (inLava && lavaSolid)) {
            if (move.y() < SURFACE_LIFT) {
                move.setY(SURFACE_LIFT);
            }
            wasInLiquid = true;
            sinceLiquid = 0;
            return;
        }

        // Just off the surface: keep the lift while a liquid block still sits below.
        boolean overLiquid = world.block(self.x(), self.y() - 0.6, self.z()).isLiquid();
        if (wasInLiquid && overLiquid && sinceLiquid < SURFACE_HOLD_TICKS && move.y() < SURFACE_LIFT) {
            move.setY(SURFACE_LIFT);
        }
        wasInLiquid = inWater || inLava;
        sinceLiquid++;
    }

    private boolean sneakBlocked(SelfView self, boolean dipOnSneak, boolean dipOnFall, int height) {
        if (dipOnSneak && sneakHeld) {
            return true;
        }
        return dipOnFall && self.fallDistance() > height;
    }
}
