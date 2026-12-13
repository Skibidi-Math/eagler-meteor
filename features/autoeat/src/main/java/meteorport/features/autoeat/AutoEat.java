package meteorport.features.autoeat;

import incari.framework.Module;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.FloatSetting;
import incari.framework.setting.IntSetting;
import incari.framework.setting.StringSetting;
import java.util.ArrayList;
import java.util.List;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.SlotView;
import meteorport.util.InvUtils;
import meteorport.util.ModuleFlags;

/**
 * AutoEat: automatically eats food.
 *
 * <p>Meteor's thresholds (health and hunger, combined as Health, Hunger, Any or Both) start the
 * meal; the port picks the offhand's food first, then the hotbar and (when asked) the main
 * inventory, keeps the use effectively held by using the item every tick, and restores the old
 * slot when the threshold is back, pausing the combat auras as Meteor does.
 *
 * <p>Known gaps against Meteor 1:1: the food's nutrition and saturation aren't readable through
 * the facade yet, and whether the player is already eating needs the item-use hook
 * (docs/meteor/PATCHES.md, P-28 item-use state), so the food-priority setting treats every food
 * the same and the port re-uses the item each tick the way a held key would. The blacklist is one
 * string of comma-separated item ids until text lists render.
 */
public final class AutoEat extends MeteorModule {

    private static final int OFFHAND = 40;

    /** Splits the blacklist; {@code ,} is no regex. */
    private static final java.util.regex.Pattern LIST_SPLIT = java.util.regex.Pattern.compile(",");

    /** The auras the port pauses while eating, by module id. */
    private static final String[] AURAS = {"killaura", "anchoraura", "crystal-aura", "aura-bed"};

    private enum ThresholdMode {
        Health,
        Hunger,
        Any,
        Both
    }

    private final StringSetting blacklist = settings()
            .add(new StringSetting(
                    "blacklist",
                    "Blacklist",
                    "minecraft:enchanted_golden_apple,minecraft:golden_apple,minecraft:chorus_fruit,"
                            + "minecraft:poisonous_potato,minecraft:pufferfish,minecraft:chicken,"
                            + "minecraft:rotten_flesh,minecraft:spider_eye,minecraft:suspicious_stew"))
            .describedAs("Item ids not to eat, separated by commas.");
    private final BooleanSetting pauseAuras = settings().bool("pause-auras", "Pause auras", true);
    private final BooleanSetting searchInventory = settings()
            .bool("search-inventory", "Search inventory", false)
            .describedAs("Search the full inventory for food, not only the hotbar.");
    private final ChoiceSetting<ThresholdMode> thresholdMode = settings()
            .choice(
                    "threshold-mode",
                    "Threshold mode",
                    ThresholdMode.values(),
                    ThresholdMode.Any,
                    mode -> switch (mode) {
                        case Health -> "Health";
                        case Hunger -> "Hunger";
                        case Any -> "Any";
                        case Both -> "Both";
                    });
    private final FloatSetting healthThreshold =
            settings().decimal("health-threshold", "Health threshold", 1, 19, 1, 10);
    private final IntSetting hungerThreshold = settings().integer("hunger-threshold", "Hunger threshold", 1, 19, 16);

    private boolean eating;
    private int slot = -1;
    private int prevSlot = -1;
    private final List<String> pausedAuras = new ArrayList<>();

    public AutoEat() {
        super("autoeat", "Auto Eat", "Automatically eats food.", MeteorCategory.PLAYER);
        tickEveryTick();
    }

    @Override
    protected void onDisable() {
        stopEating();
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

        if (eating) {
            if (!shouldEat(self)) {
                stopEating();
                return;
            }
            if (slot != OFFHAND && !isEdible(self.slot(slot))) {
                slot = findSlot(self);
                if (slot == -1) {
                    stopEating();
                    return;
                }
            }
            use(self);
            return;
        }

        if (shouldEat(self)) {
            startEating(self);
        }
    }

    private void startEating(SelfView self) {
        slot = findSlot(self);
        if (slot == -1) {
            return;
        }
        prevSlot = self.selectedSlot();
        use(self);
        eating = true;
        pauseAuras(true);
    }

    private void use(SelfView self) {
        if (slot != OFFHAND && slot != self.selectedSlot()) {
            self.setSelectedSlot(slot);
        }
        self.useItem();
    }

    private void stopEating() {
        if (!eating) {
            return;
        }
        MeteorGame game = meteor();
        if (game != null && game.self() != null && prevSlot >= 0 && prevSlot != OFFHAND) {
            game.self().setSelectedSlot(prevSlot);
        }
        eating = false;
        slot = -1;
        prevSlot = -1;
        pauseAuras(false);
    }

    private boolean shouldEat(SelfView self) {
        boolean healthLow = self.health() + self.absorption() <= healthThreshold.get();
        boolean hungerLow = self.food() <= hungerThreshold.get();
        boolean trigger =
                switch (thresholdMode.get()) {
                    case Health -> healthLow;
                    case Hunger -> hungerLow;
                    case Any -> healthLow || hungerLow;
                    case Both -> healthLow && hungerLow;
                };
        if (ModuleFlags.AUTO_GAP_EATING.get()) {
            return false; // AutoGap is mid-eat; the two don't fight over the hotbar (Meteor's isEating)
        }
        return trigger && self.food() < 20 && findSlot(self) != -1;
    }

    /** Offhand first, then the hotbar in order, then the main inventory when the setting allows. */
    private int findSlot(SelfView self) {
        if (isEdible(self.slot(OFFHAND))) {
            return OFFHAND;
        }
        // Meteor scans the hotbar first, the whole inventory when search-inventory is on.
        for (int i = 0; i < 9; i++) {
            if (isEdible(self.slot(i))) {
                return i;
            }
        }
        if (searchInventory.get()) {
            for (int i = 9; i < 36; i++) {
                if (isEdible(self.slot(i))) {
                    // setSelectedSlot only takes hotbar 0-8: swap the stack up first.
                    for (int h = 0; h < 9; h++) {
                        if (self.slot(h).empty() || !isEdible(self.slot(h))) {
                            InvUtils.move(self, i, h);
                            return h;
                        }
                    }
                    return -1; // no room in the hotbar
                }
            }
        }
        return -1;
    }

    private boolean isEdible(SlotView stack) {
        return !stack.empty() && stack.isFood() && !blacklisted(stack.itemId());
    }

    @SuppressWarnings("StringSplitter")
    private boolean blacklisted(String itemId) {
        for (String id : LIST_SPLIT.split(blacklist.get())) {
            if (itemId.equals(id.trim())) {
                return true;
            }
        }
        return false;
    }

    private void pauseAuras(boolean pause) {
        if (!pauseAuras.get()) {
            return;
        }
        for (String id : AURAS) {
            Module module = system().module(id);
            if (module == null) {
                continue;
            }
            if (pause && module.isEnabled()) {
                pausedAuras.add(id);
                module.setEnabled(false);
            } else if (!pause && pausedAuras.contains(id)) {
                module.setEnabled(true);
            }
        }
        if (!pause) {
            pausedAuras.clear();
        }
    }
}
