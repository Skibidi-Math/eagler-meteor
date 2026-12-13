package meteorport.features.handview;

import incari.framework.event.Events;
import incari.framework.event.HeldItem;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;

/**
 * Hand View: changes how your hands draw in first person, Meteor's HandView.
 *
 * <p>Each frame, for each hand, the port takes the game's hand-item draw and resizes it: the
 * main-hand and off-hand scale settings shrink or grow the held item toward the hand that holds
 * it, and the lower settings push it down the screen, the way Meteor's position group does.
 *
 * <p>Known gaps against Meteor 1:1: Meteor moves, rotates and scales each hand in full
 * (vector3d position, rotation and scale per hand), follows the rotations manager's server-side
 * angles, poses empty arms, swaps in 1.7's poses and changes the swing. The facade's hand event
 * carries scale and a lower offset only — position, rotation, swing speed, arm poses and empty
 * hands need the hand render pipeline's hooks (see the README).
 */
public final class HandView extends MeteorModule {

    private final FloatSetting mainScale = settings()
            .decimal("main-scale", "Main hand scale", 0.1f, 5, 0.1f, 1)
            .describedAs("How big the main hand's item draws.");
    private final FloatSetting mainLower = settings()
            .decimal("main-lower", "Main hand lower", 0, 1, 0.05f, 0)
            .describedAs("How far down the main hand's item sits.");
    private final FloatSetting offScale = settings()
            .decimal("off-scale", "Off hand scale", 0.1f, 5, 0.1f, 1)
            .describedAs("How big the off hand's item draws.");
    private final FloatSetting offLower = settings()
            .decimal("off-lower", "Off hand lower", 0, 1, 0.05f, 0)
            .describedAs("How far down the off hand's item sits.");
    private final BooleanSetting whileUsing = settings()
            .bool("while-using", "While using", false)
            .describedAs("Keeps the tweaks on while the item is in use (eating, blocking).");

    public HandView() {
        super("hand-view", "Hand View", "Changes how your hands draw in first person.", MeteorCategory.RENDER);
        on(Events.HELD_ITEM, this::onHeldItem);
    }

    private void onHeldItem(HeldItem hand) {
        MeteorGame game = meteor();
        if (game == null || (!whileUsing.get() && hand.using())) {
            return;
        }
        float scale = hand.mainHand() ? mainScale.get() : offScale.get();
        float lower = hand.mainHand() ? mainLower.get() : offLower.get();
        if (scale != 1) {
            hand.setScale(scale);
        }
        if (lower > 0) {
            hand.setLower(lower);
        }
    }
}
