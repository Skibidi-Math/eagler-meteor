package meteorport.features.autowasp;

import incari.framework.event.Events;
import incari.framework.event.PlayerMove;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import org.jspecify.annotations.Nullable;

/**
 * AutoWasp: follows a player through the air on an elytra, Meteor's way.
 *
 * <p>With an elytra on your chest, the module picks the nearest valid player as its target and,
 * once you're airborne, sets every physics step's velocity straight at the target (their motion
 * predicted in, the offset applied, the descent slowed when they stand near the ground). On the
 * ground it hops to get you airborne.
 *
 * <p>Known gaps against Meteor 1:1: starting the glide needs the elytra-start command packet,
 * which the facade can't construct (no listed hook covers command packets) - the port jumps and
 * steers, but the glide itself begins by vanilla means (a firework, riptide or another module).
 * Whether you're gliding is inferred from an elytra on the chest while airborne (no gliding flag
 * on the facade, P-17), the {@code offset} vector becomes three decimal settings (no vector
 * builder yet), and the corner-exact landing avoidance samples the block under the target's centre.
 */
public final class AutoWasp extends MeteorModule {

    private enum Action {
        /** Turns the module off when the target is lost. */
        Toggle,
        /** Picks a new nearest target. */
        ChooseNewTarget,
        /** Leaves the server. */
        Disconnect
    }

    private static final String ELYTRA = "minecraft:elytra";

    private final FloatSetting horizontalSpeed = settings()
            .decimal("horizontal-speed", "Horizontal speed", 0, 10, 0.1f, 2.0f)
            .describedAs("Horizontal elytra speed, blocks per tick.");
    private final FloatSetting verticalSpeed = settings()
            .decimal("vertical-speed", "Vertical speed", 0, 10, 0.1f, 3.0f)
            .describedAs("Vertical elytra speed, blocks per tick.");
    private final BooleanSetting avoidLanding = settings()
            .bool("avoid-landing", "Avoid landing", true)
            .describedAs("Tries to avoid landing if your target is on the ground.");
    private final BooleanSetting predictMovement = settings()
            .bool("predict-movement", "Predict movement", true)
            .describedAs("Aims where the target is going, not where they are.");
    private final BooleanSetting onlyFriends = settings()
            .bool("only-friends", "Only friends", false)
            .describedAs("Only follows players on your friends list.");
    private final FloatSetting offsetX = settings()
            .decimal("offset-x", "Offset X", -5, 5, 0.1f, 0)
            .describedAs("How far to hover from the target, along X.");
    private final FloatSetting offsetY = settings()
            .decimal("offset-y", "Offset Y", -5, 5, 0.1f, 0)
            .describedAs("How far to hover from the target, along Y.");
    private final FloatSetting offsetZ = settings()
            .decimal("offset-z", "Offset Z", -5, 5, 0.1f, 0)
            .describedAs("How far to hover from the target, along Z.");
    private final ChoiceSetting<Action> action = settings()
            .choice(
                    "action-on-target-loss",
                    "Action on target loss",
                    Action.values(),
                    Action.Toggle,
                    value -> switch (value) {
                        case Toggle -> "Toggle module";
                        case ChooseNewTarget -> "Choose new target";
                        case Disconnect -> "Disconnect";
                    });

    private int targetId = -1;
    private int jumpTimer;

    public AutoWasp() {
        super("auto-wasp", "Auto Wasp", "Wasps for you, in a straight line to the target.", MeteorCategory.MOVEMENT);
        tickEveryTick();
        on(Events.MOVE, this::onMove);
    }

    @Override
    protected void onEnable() {
        targetId = -1;
        jumpTimer = 0;
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || world == null || self.dead()) {
            return;
        }

        EntityView target = currentTarget(game, self);
        if (target == null) {
            if (targetId >= 0) {
                warning("Lost target!");
                targetId = -1;
                if (action.get() == Action.Disconnect) {
                    game.disconnect("Auto Wasp: lost target");
                    return;
                }
                if (action.get() == Action.Toggle) {
                    toggle();
                    return;
                }
            }
            if (!pickTarget(game, self)) {
                return;
            }
            target = currentTarget(game, self);
            if (target == null) {
                return;
            }
            info(target.name() + " set as target.");
        }

        if (!ELYTRA.equals(self.slot(37).itemId())) {
            return;
        }
        if (self.onGround()) {
            jumpTimer++;
            if (jumpTimer >= 4) {
                jumpTimer = 0;
            }
            self.jump();
        } else {
            jumpTimer = 0;
        }
    }

    private boolean pickTarget(MeteorGame game, SelfView self) {
        EntityView best = null;
        double bestDistance = Double.MAX_VALUE;
        for (EntityView entity : game.entities()) {
            if (!entity.isPlayer() || entity.dead() || entity.health() <= 0) {
                continue;
            }
            if (onlyFriends.get() && !meteorport.util.FriendSystem.isFriend(entity.name())) {
                continue;
            }
            double distance = entity.distanceTo(self.x(), self.y(), self.z());
            if (distance <= 0.5 || distance >= bestDistance) {
                continue;
            }
            best = entity;
            bestDistance = distance;
        }
        if (best == null) {
            error("No valid targets.");
            toggle();
            return false;
        }
        targetId = best.id();
        return true;
    }

    private @Nullable EntityView currentTarget(MeteorGame game, SelfView self) {
        if (targetId < 0) {
            return null;
        }
        EntityView entity = game.entity(targetId);
        if (entity == null
                || entity.dead()
                || entity.health() <= 0
                || entity.distanceTo(self.x(), self.y(), self.z()) <= 0.5) {
            return null;
        }
        return entity;
    }

    private void onMove(PlayerMove move) {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || world == null || self.dead() || self.onGround()) {
            return;
        }
        if (!ELYTRA.equals(self.slot(37).itemId())) {
            return;
        }
        EntityView target = currentTarget(game, self);
        if (target == null) {
            return;
        }

        double targetX = target.x() + offsetX.get();
        double targetY = target.y() + offsetY.get();
        double targetZ = target.z() + offsetZ.get();
        if (predictMovement.get()) {
            targetX += target.velX();
            targetY += target.velY();
            targetZ += target.velZ();
        }
        if (avoidLanding.get() && Math.abs(targetY - Math.floor(targetY)) <= 0.25) {
            int floorX = (int) Math.floor(targetX);
            int floorY = (int) Math.floor(targetY) - 1;
            int floorZ = (int) Math.floor(targetZ);
            if (world.block(floorX, floorY, floorZ).isSolid()) {
                targetY = floorY + 1.25;
            }
        }

        double xDist = targetX - self.x();
        double zDist = targetZ - self.z();
        double yDist = targetY - self.y();
        double absX = Math.abs(xDist);
        double absZ = Math.abs(zDist);

        double xVel = 0;
        double zVel = 0;
        if (absX > 1.0E-5 || absZ > 1.0E-5) {
            double diag = 1 / Math.sqrt(absX * absX + absZ * absZ);
            if (absX > 1.0E-5) {
                xVel = absX < horizontalSpeed.get() ? xDist : horizontalSpeed.get() * Math.signum(xDist);
                xVel *= absX * diag;
            }
            if (absZ > 1.0E-5) {
                zVel = absZ < horizontalSpeed.get() ? zDist : horizontalSpeed.get() * Math.signum(zDist);
                zVel *= absZ * diag;
            }
        }
        double yVel = 0;
        if (Math.abs(yDist) > 1.0E-5) {
            yVel = Math.abs(yDist) < verticalSpeed.get() ? yDist : verticalSpeed.get() * Math.signum(yDist);
        }

        move.set(xVel, yVel, zVel);
    }
}
