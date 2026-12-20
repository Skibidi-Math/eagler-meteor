package meteorport.features.triggerbot;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.HitView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.EntityUtils;
import meteorport.util.Utils;

/**
 * Trigger Bot: attacks whatever your crosshair is over, Meteor's careful-aim combat module.
 *
 * <p>Every tick the port raycasts from the eyes, checks the entity under the crosshair against
 * the same targeting toggles Kill Aura uses, and swings when the attack cooldown is charged.
 * Visibility is checked through the world, so targets behind walls wait until walls-range or a
 * clear line.
 */
public final class TriggerBot extends MeteorModule {

    private final FloatSetting range =
            settings().decimal("range", "Range", 0, 6, 0.1f, 4.5f).describedAs("How far the crosshair may reach.");
    private final BooleanSetting players = settings().bool("players", "Players", true);
    private final BooleanSetting animals = settings().bool("animals", "Animals", false);
    private final BooleanSetting monsters = settings().bool("monsters", "Monsters", true);
    private final BooleanSetting others = settings().bool("others", "Other living things", false);

    private final Utils.Timer delay = new Utils.Timer();

    public TriggerBot() {
        super("triggerbot", "Trigger Bot", "Attacks whatever your crosshair is over.", MeteorCategory.COMBAT);
        tickEveryTick();
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || self.dead() || world == null || "spectator".equals(self.gameMode())) {
            return;
        }

        HitView hit = self.raycast(range.get());
        if (!"entity".equals(hit.kind()) || hit.entityId() < 0) {
            return;
        }
        EntityView target = game.entity(hit.entityId());
        if (target == null
                || !EntityUtils.combatTarget(target, players.get(), animals.get(), monsters.get(), others.get())) {
            return;
        }
        if (!EntityUtils.isVisible(world, self, target)) {
            return;
        }
        if (game.attackStrength() >= 0.9f && self.attack(target.id())) {
            delay.reset();
        }
    }
}
