package meteorport.features.expthrower;

import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.util.InvUtils;
import meteorport.util.Rotations;

/**
 * EXPThrower: automatically throws XP bottles from your hotbar.
 *
 * <p>While the module is on, a bottle from the hotbar is thrown straight down every tick: the
 * port queues a rotation with the player's yaw and a pitch of 90 through the server-side rotation
 * queue, selects the bottle's slot, uses it, and puts the old slot back, Meteor's sequence with
 * its swap-back.
 *
 * <p>Nothing is missing from the facade here; the module is a straight port of Meteor's tick
 * handler and is meant for mending setups, where the bottles repair what you hold.
 */
public final class EXPThrower extends MeteorModule {

    private static final String BOTTLE = "minecraft:experience_bottle";

    public EXPThrower() {
        super("expthrower", "EXP Thrower", "Automatically throws XP bottles from your hotbar.", MeteorCategory.PLAYER);
        tickEveryTick();
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead() || !self.openScreen().isEmpty()) {
            return;
        }
        if (InvUtils.findHotbar(self, BOTTLE) == -1) {
            return;
        }

        Rotations.queue(self.yaw(), 90.0f, Rotations.PRIORITY_MEDIUM, 1, false);
        if (InvUtils.selectItem(this, self, BOTTLE) != -1) {
            self.useItem();
            InvUtils.restore(this, self);
        }
    }
}
