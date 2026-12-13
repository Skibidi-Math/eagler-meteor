package meteorport.features.autogap;

import incari.framework.Module;
import incari.framework.game.EffectView;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.SlotView;
import meteorport.util.ModuleFlags;

/**
 * AutoGap: automatically eats Gaps or E-Gaps.
 *
 * <p>The health group is Meteor's: eat a golden apple (or an enchanted one when allowed) once
 * health plus absorption drops under the threshold, keep the use pressed through the port's
 * repeated uses, restore the slot after. The potion group reads the player's own effects off the
 * framework's player view: when Regeneration, Fire Resistance or Absorption has run out (or is
 * about to, with the expiry threshold), the meal starts, and Fire Resistance and Absorption demand
 * an E-Gap, as Meteor's requires-EGap flag does.
 *
 * <p>Known gaps against Meteor 1:1 (docs/meteor/PATCHES.md): the potion names come from the
 * effect view's display names, which follow the client's language until the effect-id hook (P-43
 * status effect access) lands; whether the player is already eating needs the item-use hook
 * (P-28 item-use state), so the port re-uses the item each tick the way a held key would.
 */
public final class AutoGap extends MeteorModule {

    private static final String GAP = "minecraft:golden_apple";
    private static final String EGAP = "minecraft:enchanted_golden_apple";
    private static final String[] AURAS = {"killaura", "crystal-aura", "anchoraura", "aura-bed"};

    private final BooleanSetting allowEgap = settings().bool("allow-egap", "Allow E-Gap", true);
    private final BooleanSetting always = settings().bool("always", "Always", false);
    private final BooleanSetting pauseAuras = settings().bool("pause-auras", "Pause auras", true);
    private final BooleanSetting beforeExpiry = settings().bool("before-expiry", "Before expiry", false);
    private final IntSetting expiryThreshold = settings()
            .integer("expiry-threshold", "Expiry threshold", 0, 200, 60)
            .describedAs("Ticks before an effect ends that already count as ended.");
    private final BooleanSetting potionsRegeneration = settings().bool("potions-regeneration", "Regeneration", false);
    private final BooleanSetting potionsFireResistance =
            settings().bool("potions-fire-resistance", "Fire Resistance", true).describedAs("Requires E-Gaps.");
    private final BooleanSetting potionsAbsorption =
            settings().bool("potions-absorption", "Absorption", false).describedAs("Requires E-Gaps.");
    private final BooleanSetting healthEnabled = settings().bool("health-enabled", "Health enabled", true);
    private final IntSetting healthThreshold = settings()
            .integer("health-threshold", "Health threshold", 0, 40, 20)
            .describedAs("Health plus absorption to eat at, in half-hearts.");

    private boolean requiresEGap;
    private boolean eating;
    private int slot = -1;
    private int prevSlot = -1;
    private final List<String> pausedAuras = new ArrayList<>();

    public AutoGap() {
        super("autogap", "Auto Gap", "Automatically eats Gaps or E-Gaps.", MeteorCategory.PLAYER);
        tickEveryTick();
    }

    @Override
    protected void onDisable() {
        if (eating) {
            stopEating();
        }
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

        requiresEGap = false;
        if (eating && !shouldEat(game, self)) {
            stopEating();
            return;
        }
        if (!eating && shouldEat(game, self)) {
            slot = findSlot(self);
            if (slot == -1) {
                return;
            }
            prevSlot = self.selectedSlot();
            eating = true;
            ModuleFlags.AUTO_GAP_EATING.set(true);
            pauseAuras(true);
        }
        if (eating) {
            if (slot != self.selectedSlot()) {
                self.setSelectedSlot(slot);
            }
            self.useItem();
        }
    }

    private boolean shouldEat(MeteorGame game, SelfView self) {
        if (always.get()) {
            return true;
        }
        if (shouldEatPotions(game)) {
            return true;
        }
        return healthEnabled.get() && Math.round(self.health() + self.absorption()) < healthThreshold.get();
    }

    /** The potion group: an effect missing (or near its end) asks for a gap. */
    private boolean shouldEatPotions(MeteorGame game) {
        if (potionsRegeneration.get() && missing(game, "regeneration")) {
            return true;
        }
        if (potionsFireResistance.get() && missing(game, "fire resistance")) {
            requiresEGap = true;
            return true;
        }
        if (potionsAbsorption.get() && missing(game, "absorption")) {
            requiresEGap = true;
            return true;
        }
        return false;
    }

    /** Whether the named effect is absent, or expires inside the threshold. */
    private boolean missing(MeteorGame game, String lowerName) {
        var player = game.player();
        if (player == null) {
            return false;
        }
        for (int i = 0; i < player.effectCount(); i++) {
            EffectView effect = player.effect(i);
            if (!effect.name().toLowerCase(Locale.ROOT).contains(lowerName)) {
                continue;
            }
            if (effect.isInfinite()) {
                return false;
            }
            return beforeExpiry.get() && effect.duration() <= expiryThreshold.get();
        }
        return true;
    }

    private int findSlot(SelfView self) {
        for (int i = 0; i < 9; i++) {
            SlotView stack = self.slot(i);
            if (stack.empty()) {
                continue;
            }
            if (stack.itemId().equals(EGAP) && allowEgap.get()) {
                return i;
            }
            if (stack.itemId().equals(GAP) && !requiresEGap) {
                return i;
            }
        }
        return -1;
    }

    private void stopEating() {
        MeteorGame game = meteor();
        if (game != null && game.self() != null && prevSlot >= 0) {
            game.self().setSelectedSlot(prevSlot);
        }
        eating = false;
        ModuleFlags.AUTO_GAP_EATING.set(false);
        slot = -1;
        prevSlot = -1;
        if (game == null || !pauseAuras.get()) {
            return;
        }
        for (String id : pausedAuras) {
            Module module = system().module(id);
            if (module != null) {
                module.setEnabled(true);
            }
        }
        pausedAuras.clear();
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
            }
        }
    }
}
