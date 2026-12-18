package meteorport.features.autonametag;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import java.util.List;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.util.EntityUtils;
import meteorport.util.InvUtils;
import meteorport.util.Rotations;
import meteorport.util.Utils;

/**
 * Auto Nametag: uses nametags on the entities around you.
 *
 * <p>The port finds a name tag in the hotbar, picks the nearest living target, turns toward it
 * through the rotations manager, and uses the held item with the crosshair on the entity, which
 * the adapter resolves as the entity interaction. A bounded cooldown table keeps one use per
 * entity per window so a single tag doesn't get spent twenty times in a row.
 *
 * <p>Known gaps against Meteor 1:1: the entity-type whitelist becomes the living-non-player
 * filter, and the renametag toggle can't tell a nametagged entity from a plain one, which needs
 * custom-name reads (docs/meteor/PATCHES.md, P-17; Meteor reads the entity's
 * {@code hasCustomName()}); until then every target is nametagged once per cooldown.
 */
public final class AutoNametag extends MeteorModule {

    private static final String NAME_TAG = "minecraft:name_tag";
    private static final int REMEMBERED = 64;

    private final IntSetting range =
            settings().integer("range", "Range", 1, 6, 5).describedAs("How far away an entity may be.");
    private final IntSetting cooldown = settings()
            .integer("cooldown", "Cooldown (ticks)", 20, 1200, 100)
            .describedAs("Ticks to leave an entity alone after using a tag on it.");
    private final BooleanSetting rotate =
            settings().bool("rotate", "Rotate", true).describedAs("Turns toward the entity being nametagged.");

    private final int[] usedIds = new int[REMEMBERED];
    private final int[] usedTicks = new int[REMEMBERED];
    private int tickCounter;
    private final Utils.Timer warnTimer = new Utils.Timer();

    public AutoNametag() {
        super("autonametag", "Auto Nametag", "Uses nametags on the entities around you.", MeteorCategory.WORLD);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        java.util.Arrays.fill(usedIds, -1);
        tickCounter = 0;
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
        tickCounter++;

        int tagSlot = InvUtils.findHotbar(self, NAME_TAG);
        if (tagSlot < 0) {
            if (warnTimer.passed(5000)) {
                warning("No name tag in the hotbar.");
            }
            return;
        }

        List<EntityView> targets = EntityUtils.targets(
                game, range.get(), entity -> entity.isLiving() && !entity.isPlayer() && !entity.dead());
        for (EntityView entity : targets) {
            if (coolingDown(entity.id())) {
                continue;
            }
            InvUtils.select(self, tagSlot);
            if (rotate.get()) {
                Rotations.Rotation aim = Rotations.toEntity(self.x(), self.eyeY(), self.z(), entity);
                Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_MEDIUM, 2, false);
            }
            self.useItem();
            self.swingHand(false);
            remember(entity.id());
            return;
        }
    }

    private boolean coolingDown(int id) {
        for (int i = 0; i < REMEMBERED; i++) {
            if (usedIds[i] == id) {
                if (tickCounter - usedTicks[i] < cooldown.get()) {
                    return true;
                }
                usedIds[i] = -1;
            }
        }
        return false;
    }

    private void remember(int id) {
        for (int i = 0; i < REMEMBERED; i++) {
            if (usedIds[i] == id) {
                usedTicks[i] = tickCounter;
                return;
            }
        }
        int slot = tickCounter % REMEMBERED;
        usedIds[slot] = id;
        usedTicks[slot] = tickCounter;
    }
}
