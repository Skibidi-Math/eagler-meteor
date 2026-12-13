package meteorport.features.trajectories;

import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ColorSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.RenderUtils;

/**
 * Trajectories: predicts where the held projectile lands, Meteor's Trajectories.
 *
 * <p>Each frame, when the player holds a throwable, the port integrates its flight from the eyes
 * along the view with the item's own launch profile: snowballs, eggs, pearls and wind charges
 * leave at 1.5 a tick under 0.03 gravity, splash potions at 0.5, experience bottles at 0.7 under
 * 0.07, arrows at 3.0 and tridents at 2.5 under 0.05, all with the game's 0.99 drag, for
 * {@code steps} ticks. A line joins each step through the canvas, the path stops at the first
 * solid block, and the landing block gets the box, as Meteor draws its hit quad.
 *
 * <p>Known gaps against Meteor 1:1: Meteor's simulator also handles crossbows with multishot,
 * charge-dependent bow speed and entity hits; the port simulates the one held item at full draw
 * and stops at blocks only. Other players' paths and fired projectiles would need the same math
 * over their views; the ground boxes are whole-block, not Meteor's quarter-block hit quads,
 * because the canvas takes block corners.
 */
public final class Trajectories extends MeteorModule {

    private enum Item {
        /** Nothing simulated. */
        None,
        /** Snowballs, eggs, pearls, wind charges: 1.5 a tick under 0.03 gravity. */
        Thrown,
        /** Splash and lingering potions: 0.5 a tick. */
        Potion,
        /** Experience bottles: 0.7 a tick under 0.07 gravity. */
        XPBottle,
        /** Bows and crossbows at full draw: 3.0 a tick. */
        Weapon,
        /** The trident: 2.5 a tick. */
        Trident
    }

    /** One projectile's flight: launch speed, gravity and drag per tick, at full draw. */
    private record Profile(double speed, double gravity, double drag) {}

    private static final Profile SNOW = new Profile(1.5, 0.03, 0.99);
    private static final Profile POTION = new Profile(0.5, 0.05, 0.99);
    private static final Profile XP = new Profile(0.7, 0.07, 0.99);
    private static final Profile ARROW = new Profile(3.0, 0.05, 0.99);
    private static final Profile TRIDENT = new Profile(2.5, 0.05, 0.99);

    private final IntSetting steps = settings()
            .integer("simulation-steps", "Simulation steps", 8, 256, 64)
            .describedAs("How many ticks of flight to draw.");
    private final BooleanSetting thrown = settings().bool("thrown", "Throwables", true);
    private final BooleanSetting weapons = settings().bool("weapons", "Arrows and tridents", true);
    private final ColorSetting lineColor = settings().add(new ColorSetting("line-color", "Path", 0xFF9600, true));
    private final ColorSetting landingColor =
            settings().add(new ColorSetting("landing-color", "Landing", 0xFF9600, true));

    public Trajectories() {
        super("trajectories", "Trajectories", "Predicts the flight of the projectile you hold.", MeteorCategory.RENDER);
        on(Events.WORLD, this::onWorld);
    }

    private void onWorld(WorldCanvas canvas) {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || self.dead() || world == null) {
            return;
        }
        Item held = heldItem(self);
        if (held == Item.None) {
            return;
        }
        Profile profile = profileOf(held);

        double yaw = Math.toRadians(self.yaw());
        double pitch = Math.toRadians(self.pitch());
        double cosPitch = Math.cos(pitch);
        double vx = -Math.sin(yaw) * cosPitch * profile.speed();
        double vy = -Math.sin(pitch) * profile.speed();
        double vz = Math.cos(yaw) * cosPitch * profile.speed();
        double x = self.x();
        double y = self.eyeY();
        double z = self.z();
        int argb = lineColor.get();
        int landing = landingColor.get();

        for (int i = 0; i < steps.get(); i++) {
            double nextX = x + vx;
            double nextY = y + vy;
            double nextZ = z + vz;
            RenderUtils.line(canvas, x, y, z, nextX, nextY, nextZ, argb);
            if (world.block((int) Math.floor(nextX), (int) Math.floor(nextY), (int) Math.floor(nextZ))
                    .isSolid()) {
                RenderUtils.box(
                        canvas,
                        (int) Math.floor(nextX),
                        (int) Math.floor(nextY),
                        (int) Math.floor(nextZ),
                        (int) Math.floor(nextX) + 1,
                        (int) Math.floor(nextY) + 1,
                        (int) Math.floor(nextZ) + 1,
                        landingColor.get(),
                        landing);
                return;
            }
            x = nextX;
            y = nextY;
            z = nextZ;
            vy -= profile.gravity();
            vx *= profile.drag();
            vy *= profile.drag();
            vz *= profile.drag();
        }
    }

    /** The flight profile for a classified held item. */
    private Profile profileOf(Item held) {
        return switch (held) {
            case Thrown -> SNOW;
            case Potion -> POTION;
            case XPBottle -> XP;
            case Weapon -> ARROW;
            case Trident -> TRIDENT;
            case None -> throw new IllegalStateException("no profile for a held item");
        };
    }

    /** What the held item simulates as, from its id. */
    private Item heldItem(SelfView self) {
        String held = self.heldItemId();
        if (held.endsWith("_snowball")
                || held.endsWith("_egg")
                || held.endsWith("ender_pearl")
                || held.endsWith("wind_charge")) {
            return thrown.get() ? Item.Thrown : Item.None;
        }
        if (held.endsWith("splash_potion") || held.endsWith("lingering_potion")) {
            return thrown.get() ? Item.Potion : Item.None;
        }
        if (held.endsWith("experience_bottle")) {
            return thrown.get() ? Item.XPBottle : Item.None;
        }
        if (held.endsWith("_arrow") || held.endsWith("_bow") || held.endsWith("_crossbow")) {
            return weapons.get() ? Item.Weapon : Item.None;
        }
        if (held.endsWith("trident")) {
            return weapons.get() ? Item.Trident : Item.None;
        }
        return Item.None;
    }
}
