package meteorport.features.autolog;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.SlotView;
import meteorport.util.EntityUtils;

/**
 * Auto Log: disconnects when your health drops too low, Meteor's panic button.
 *
 * <p>The health threshold disconnects at once. Totem pops are counted the Meteor way: when the
 * offhand totem disappears without the player swapping it, a pop happened, and at the threshold
 * the client logs. (Meteor reads the server's EntityStatus 35 event; the port's heuristic also
 * counts a manual offhand move — reading the packet payload is hook P-42.) The entities group
 * disconnects when too many players crowd inside the range.
 *
 * <p>Known gap against Meteor 1:1: Meteor's smart mode predicts the damage of an incoming
 * explosion or fall from packets; the port adds that with the damage-prediction hooks
 * (docs/meteor/PATCHES.md, P-09). Auto Reconnect coupling lands with that module.
 */
public final class AutoLog extends MeteorModule {

    private static final int OFFHAND = 40;

    private final IntSetting health =
            settings().integer("health", "Health", 0, 19, 6).describedAs("Disconnect at this health, in half-hearts.");
    private final IntSetting totemPops = settings()
            .integer("totem-pops", "Totem pops", 0, 36, 0)
            .describedAs("Disconnect after this many totems have popped in a row; 0 to ignore.");
    private final IntSetting entityThreshold = settings()
            .integer("entity-threshold", "Player threshold", 0, 64, 0)
            .describedAs("Disconnect when this many players are within range; 0 to ignore.");
    private final IntSetting entityRange = settings()
            .integer("entity-range", "Player range", 1, 128, 32)
            .describedAs("How near players count for the threshold.");
    private final BooleanSetting toggleOff =
            settings().bool("toggle-off", "Toggle off", true).describedAs("Turns the module off once it has logged.");

    private int pops;
    private boolean offhandWasTotem;

    public AutoLog() {
        super("autolog", "Auto Log", "Disconnects when your health drops too low.", MeteorCategory.COMBAT);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        pops = 0;
        offhandWasTotem = false;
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

        SlotView offhand = self.slot(OFFHAND);
        if (offhandWasTotem && !offhand.isTotem()) {
            pops++;
            if (totemPops.get() > 0 && pops >= totemPops.get()) {
                log(game, "totem pops");
                return;
            }
        }
        offhandWasTotem = offhand.isTotem();

        if (health.get() > 0 && self.health() <= health.get()) {
            log(game, "health");
            return;
        }

        if (entityThreshold.get() > 0) {
            int near = EntityUtils.targets(
                            game, entityRange.get(), entity -> entity.isPlayer() && entity.isLiving() && !entity.dead())
                    .size();
            if (near >= entityThreshold.get()) {
                log(game, "players");
            }
        }
    }

    private void log(MeteorGame game, String reason) {
        game.disconnect("Auto Log: " + reason + " crossed the threshold.");
        if (toggleOff.get()) {
            setEnabled(false);
        }
        pops = 0;
    }
}
