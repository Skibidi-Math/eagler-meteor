package meteorport.features.autototem;

import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.SlotView;
import meteorport.util.InvUtils;
import meteorport.util.Utils;

/**
 * Auto Totem: keeps a totem of undying in your offhand, Meteor's survival staple.
 *
 * <p>Always mode refills the offhand the tick it empties. Smart mode waits until your health
 * drops under the threshold (Meteor also predicts explosion and fall damage from packets; the
 * port adds the damage-prediction hooks later, docs/meteor/PATCHES.md P-09). The delay setting
 * spaces swaps out so the server doesn't see a machine-gun inventory.
 */
public final class AutoTotem extends MeteorModule {

    private enum Mode {
        /** Refill the offhand as soon as it empties. */
        Always,
        /** Refill once your health drops under the threshold. */
        Smart
    }

    private static final String TOTEM = "minecraft:totem_of_undying";
    private static final int OFFHAND = 40;

    private final ChoiceSetting<Mode> mode = settings()
            .choice("mode", "Mode", Mode.values(), Mode.Smart, value -> switch (value) {
                case Always -> "Always";
                case Smart -> "Smart";
            });
    private final IntSetting delay =
            settings().integer("delay", "Delay (ticks)", 0, 20, 0).describedAs("Ticks to wait between swaps.");
    private final IntSetting health = settings()
            .integer("health", "Health", 1, 36, 10)
            .describedAs("The health Smart mode waits for, in half-hearts.");

    private final Utils.Timer swapTimer = new Utils.Timer();
    private int cooldown;

    public AutoTotem() {
        super("autototem", "Auto Totem", "Keeps a totem of undying in your offhand.", MeteorCategory.COMBAT);
        tickEveryTick();
    }

    @Override
    protected void onTick() {
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead()) {
            return;
        }

        SlotView offhand = self.slot(OFFHAND);
        if (offhand.isTotem()) {
            return;
        }
        if (mode.get() == Mode.Smart && self.health() + self.absorption() > health.get()) {
            return;
        }
        if (delay.get() > 0 && !swapTimer.passed(delay.get() * 50L)) {
            return;
        }

        int totemSlot = InvUtils.find(self, 0, OFFHAND, TOTEM);
        if (totemSlot >= 0) {
            self.swapSlots(totemSlot, OFFHAND);
            swapTimer.reset();
            cooldown = Math.max(0, delay.get());
        }
    }
}
