package meteorport.features.aimassist;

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
 * Aim Assist: helps your aim toward the nearest target, Meteor's gentle aim module.
 *
 * <p>Each tick the port takes the nearest visible target inside the range, works out the yaw and
 * pitch to its box the way Meteor's aim point does, and turns the player's real view part of the
 * way, so the assist feels like the hand moving rather than a snap. Rotations the player makes
 * themselves always win; the assist only nudges toward what it picked.
 */
public final class AimAssist extends MeteorModule {

    private final FloatSetting range =
            settings().decimal("range", "Range", 0, 6, 0.1f, 4.5f).describedAs("How far away a target may be.");
    private final FloatSetting maxTurn = settings()
            .decimal("max-turn", "Max turn (degrees)", 1, 180, 1, 30)
            .describedAs("How far the view may turn in one tick.");
    private final BooleanSetting players = settings().bool("players", "Players", true);
    private final BooleanSetting animals = settings().bool("animals", "Animals", false);
    private final BooleanSetting monsters = settings().bool("monsters", "Monsters", true);

    public AimAssist() {
        super("aimassist", "Aim Assist", "Helps your aim toward the nearest target.", MeteorCategory.COMBAT);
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

        List<EntityView> targets = EntityUtils.targets(
                game,
                range.get(),
                entity -> EntityUtils.combatTarget(entity, players.get(), animals.get(), monsters.get(), false));
        for (EntityView target : targets) {
            if (!EntityUtils.isVisible(game.worldView(), self, target)) {
                continue;
            }
            Rotations.Rotation aim = Rotations.toEntity(self.x(), self.eyeY(), self.z(), target);
            float yawStep = Rotations.yawDifference(self.yaw(), aim.yaw());
            float pitchStep = aim.pitch() - self.pitch();
            float turn = Math.min(1.0f, maxTurn.get());
            yawStep = Math.max(-turn, Math.min(turn, yawStep));
            pitchStep = Math.max(-turn, Math.min(turn, pitchStep));
            self.setRotation(self.yaw() + yawStep, self.pitch() + pitchStep);
            return;
        }
    }
}
