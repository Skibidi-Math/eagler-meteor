package meteorport.features.bowaimbot;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.FloatSetting;
import java.util.List;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.util.EntityUtils;
import meteorport.util.Rotations;

/**
 * Bow Aimbot: aims your bow, crossbow or trident at a target, Meteor's projectile module.
 *
 * <p>The port picks the nearest visible living target, then solves the projectile's arc for the
 * shot: a bow arrow leaves at 3 blocks per tick and falls 0.05 per tick, a trident the same shape
 * at riptide-less speed. The solved pitch is queued through the rotations manager, so the server
 * sees the aim while the player's view stays theirs.
 *
 * <p>Known gap against Meteor 1:1: the entity-type whitelist and sort-priority matrix become
 * group toggles and nearest-first; charge-aware crossbow timing lands with the pre-attack hook
 * (docs/meteor/PATCHES.md, P-08), and while-drawn gating needs the item-use state (P-28), so the
 * port aims the whole time the projectile weapon is held.
 */
public final class BowAimbot extends MeteorModule {

    /** Arrow launch speed, in blocks per tick, for a fully drawn bow. */
    private static final double ARROW_SPEED = 3.0;
    /** Arrow gravity per tick. */
    private static final double ARROW_GRAVITY = 0.05;

    private final FloatSetting range =
            settings().decimal("range", "Range", 0, 256, 1, 128).describedAs("How far away a target may be.");
    private final BooleanSetting players = settings().bool("players", "Players", true);
    private final BooleanSetting animals = settings().bool("animals", "Animals", false);
    private final BooleanSetting monsters = settings().bool("monsters", "Monsters", true);
    private final BooleanSetting ignoreNamed = settings().bool("ignore-named", "Ignore named mobs", true);

    public BowAimbot() {
        super("bowaimbot", "Bow Aimbot", "Aims your bow or trident at a target.", MeteorCategory.COMBAT);
        tickEveryTick();
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead()) {
            return;
        }
        String held = self.heldItemId();
        boolean isBow = held.endsWith("_bow") || held.equals("minecraft:trident");
        if (!isBow) {
            return;
        }

        List<EntityView> targets = EntityUtils.targets(
                game,
                range.get(),
                entity -> EntityUtils.combatTarget(entity, players.get(), animals.get(), monsters.get(), false)
                        && !(ignoreNamed.get()
                                && !entity.isPlayer()
                                && !entity.name().isEmpty()));
        for (EntityView target : targets) {
            if (!EntityUtils.isVisible(game.worldView(), self, target)) {
                continue;
            }
            aim(self, target);
            return;
        }
    }

    private void aim(SelfView self, EntityView target) {
        double dx = target.x() - self.x();
        double dz = target.z() - self.z();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        double dy = (target.y() + target.eyeHeight() * 0.5) - self.eyeY();

        double speed = ARROW_SPEED;
        double gravity = ARROW_GRAVITY;
        double speedSquared = speed * speed;
        // Standard ballistic solve: tan(angleUp) = (v^2 - sqrt(v^4 - g*(g*d^2 + 2*dy*v^2))) / (g*d).
        double discriminant =
                speedSquared * speedSquared - gravity * (gravity * horizontal * horizontal + 2.0 * dy * speedSquared);
        float pitch;
        if (discriminant < 0) {
            // Out of reach for a flat arc: aim high and let the arrow fall into them.
            pitch = 45.0f;
        } else {
            double angleUp = Math.atan((speedSquared - Math.sqrt(discriminant)) / (gravity * horizontal));
            // The game's pitch is positive looking DOWN, so the upward angle negates.
            pitch = (float) -Math.toDegrees(angleUp);
        }
        Rotations.Rotation yawPitch = Rotations.to(
                self.x(), self.eyeY(), self.z(), target.x(), target.y() + target.eyeHeight() * 0.5, target.z());
        Rotations.queue(yawPitch.yaw(), pitch, Rotations.PRIORITY_MEDIUM, 1, false);
    }
}
