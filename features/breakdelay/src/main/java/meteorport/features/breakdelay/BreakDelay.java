package meteorport.features.breakdelay;

import incari.framework.event.BlockBreak;
import incari.framework.event.Events;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;

/**
 * BreakDelay: changes the delay between breaking blocks.
 *
 * <p>The port holds mining back with the tools it has: after a mining tick goes through, the
 * following block-break events are cancelled for the cooldown's ticks, so the next block only
 * starts breaking once the delay has passed; with no-insta-break the first break after a left
 * click is let through and the ones after it wait the vanilla five ticks, so an instant-break
 * block isn't misbroken by the click that meant to reach it.
 *
 * <p>Known gap against Meteor 1:1 (docs/meteor/PATCHES.md, P-41 mining control): Meteor writes the
 * game's own block-break cooldown through its block-breaking-cooldown event, which pauses the
 * client's destroy progress cleanly between whole blocks. The port cancels mining ticks through the
 * block-break event instead, which spaces the same breaks out but counts the delay from every
 * mining tick rather than from a finished block.
 */
public final class BreakDelay extends MeteorModule {

    private final IntSetting cooldown =
            settings().integer("cooldown", "Cooldown (ticks)", 0, 5, 0).describedAs("Block break cooldown in ticks.");
    private final BooleanSetting noInstaBreak = settings()
            .bool("no-insta-break", "No insta break", false)
            .describedAs("Prevents you from misbreaking blocks if you can instantly break them.");

    /** Ticks of mining still to hold back. */
    private int cooldownLeft;
    /** Whether the next break after a left click goes through untouched. */
    private boolean firstAfterClick;

    public BreakDelay() {
        super("breakdelay", "Break Delay", "Changes the delay between breaking blocks.", MeteorCategory.PLAYER);
        tickEveryTick();
        on(Events.BLOCK_BREAK, this::onBlockBreak);
        on(Events.CLICK, this::onClick);
    }

    @Override
    protected void onEnable() {
        cooldownLeft = 0;
        firstAfterClick = false;
    }

    @Override
    protected void onTick() {
        if (cooldownLeft > 0) {
            cooldownLeft--;
        }
    }

    private void onClick(int button) {
        if (button == 0 && noInstaBreak.get()) {
            firstAfterClick = true;
        }
    }

    private void onBlockBreak(BlockBreak block) {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead()) {
            return;
        }

        if (firstAfterClick) {
            // Let the click's own break land, then apply the vanilla five-tick cooldown.
            firstAfterClick = false;
            cooldownLeft = 5;
            return;
        }

        if (cooldownLeft > 0) {
            block.cancel();
            return;
        }
        if (cooldown.get() > 0) {
            cooldownLeft = cooldown.get();
        }
    }
}
