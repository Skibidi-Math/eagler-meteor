package meteorport.features.bowspam;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;

/**
 * Bow Spam: releases a drawn bow at a fixed charge instead of waiting for your click, Meteor's
 * Bow Spam (its auto-bow side; the crossbow side is a documented gap).
 *
 * <p>While you hold a bow and carry arrows, the port opens the draw with the facade's item use and
 * counts the charge ticks itself; once the charge setting elapses it fires the use action again,
 * which on the adapter sends the release the server expects. {@code when-holding-right-click}
 * leaves the module passive while you're not drawing.
 *
 * <p>Known gaps against Meteor 1:1: the facade exposes no item-use state - Meteor reads {@code
 * getTicksUsingItem} and calls {@code releaseUsingItem} (docs/meteor/PATCHES.md, P-28) - so the
 * charge is the module's own counter and the release is a second use action; the same hook blocks
 * {@code when-holding-right-click} (no use-key state), which stays inert. Crossbow spam needs the
 * charged-component read on the slot view and is not attempted.
 */
public final class BowSpam extends MeteorModule {

    private final IntSetting charge = settings()
            .integer("charge", "Charge (ticks)", 4, 20, 5)
            .describedAs("How long to charge the bow before releasing.");
    private final BooleanSetting onlyWhenHoldingRightClick =
            settings().bool("when-holding-right-click", "When holding right click", false);

    private int ticks;
    private boolean drawing;

    public BowSpam() {
        super("bow-spam", "Bow Spam", "Spams bows and crossbows.", MeteorCategory.COMBAT);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        ticks = 0;
        drawing = false;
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
        if (onlyWhenHoldingRightClick.get()) {
            // The use-key state arrives with hook P-28; until then this mode stays passive.
            return;
        }

        boolean isBow = self.heldItemId().endsWith("_bow");
        if (!isBow) {
            drawing = false;
            ticks = 0;
            return;
        }
        if (!hasArrows(self) && !"creative".equals(self.gameMode())) {
            return;
        }

        if (!drawing) {
            if (self.useItem()) {
                drawing = true;
                ticks = 0;
            }
            return;
        }
        ticks++;
        if (ticks >= charge.get()) {
            // The release: a second use action stands in for releaseUsingItem until hook P-28.
            self.useItem();
            self.swingHand(false);
            drawing = false;
            ticks = 0;
        }
    }

    private static boolean hasArrows(SelfView self) {
        for (int i = 0; i < 41; i++) {
            if (i >= 36 && i < 40) {
                continue;
            }
            String item = self.slot(i).itemId();
            if (item.endsWith("_arrow")) {
                return true;
            }
        }
        return false;
    }
}
