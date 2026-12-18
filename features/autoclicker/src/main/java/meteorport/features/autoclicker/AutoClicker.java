package meteorport.features.autoclicker;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.HitView;
import meteorport.game.SelfView;

/**
 * AutoClicker: automatically clicks.
 *
 * <p>Press mode waits the set delay between clicks, then acts on whatever the crosshair holds: an
 * entity in reach for the left button (the game's own attack), the held item for the right one.
 * Hold mode repeats every tick, which lands about the same clicks a second as holding the button.
 *
 * <p>Known gap against Meteor 1:1: Meteor presses the game's mouse keys themselves, which also
 * swings at blocks and uses items on blocks. The port can't press the mouse keys yet
 * (docs/meteor/PATCHES.md, P-17 input injection), so left clicks only reach the crosshair's
 * entity and right clicks only use the item in air.
 */
public final class AutoClicker extends MeteorModule {

    private enum Mode {
        /** Off. */
        Disabled,
        /** Act every tick, like a held button. */
        Hold,
        /** Act on the delay, like a rapid press. */
        Press
    }

    private final BooleanSetting inScreens = settings()
            .bool("while-in-screens", "While in screens", true)
            .describedAs("Whether to click while a screen is open.");
    private final ChoiceSetting<Mode> leftMode = settings()
            .choice("mode-left", "Left mode", Mode.values(), Mode.Press, mode -> switch (mode) {
                case Disabled -> "Disabled";
                case Hold -> "Hold";
                case Press -> "Press";
            });
    private final IntSetting leftDelay = settings().integer("delay-left", "Left delay (ticks)", 0, 60, 2);
    private final ChoiceSetting<Mode> rightMode = settings()
            .choice("mode-right", "Right mode", Mode.values(), Mode.Press, mode -> switch (mode) {
                case Disabled -> "Disabled";
                case Hold -> "Hold";
                case Press -> "Press";
            });
    private final IntSetting rightDelay = settings().integer("delay-right", "Right delay (ticks)", 0, 60, 2);

    private int leftTimer;
    private int rightTimer;

    public AutoClicker() {
        super("autoclicker", "Auto Clicker", "Automatically clicks.", MeteorCategory.PLAYER);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        leftTimer = 0;
        rightTimer = 0;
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
        if (!inScreens.get() && !self.openScreen().isEmpty()) {
            return;
        }

        switch (leftMode.get()) {
            case Disabled -> {}
            case Hold -> leftClick(self);
            case Press -> {
                if (++leftTimer > leftDelay.get()) {
                    leftClick(self);
                    leftTimer = 0;
                }
            }
        }

        switch (rightMode.get()) {
            case Disabled -> {}
            case Hold -> self.useItem();
            case Press -> {
                if (++rightTimer > rightDelay.get()) {
                    self.useItem();
                    rightTimer = 0;
                }
            }
        }
    }

    /** The left click: the game's own attack on the crosshair's entity, if any. */
    private void leftClick(SelfView self) {
        HitView hit = self.raycast(4.5f);
        if ("entity".equals(hit.kind()) && hit.entityId() >= 0) {
            self.attack(hit.entityId());
        }
    }
}
