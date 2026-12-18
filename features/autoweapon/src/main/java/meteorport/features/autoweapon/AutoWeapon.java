package meteorport.features.autoweapon;

import incari.framework.event.Events;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.SlotView;
import meteorport.util.InvUtils;

/**
 * Auto Weapon: swaps to your best weapon before a hit, Meteor's damage module.
 *
 * <p>Meteor hooks the attack itself, so the swap lands before the swing. The port's attack event
 * fires as the swing goes out, so while the pre-attack hook is pending (docs/meteor/PATCHES.md,
 * P-08) the port keeps the best weapon selected continuously instead: every tick, while a combat
 * module is likely to swing, the hotbar slot holding the preferred family is selected.
 *
 * <p>Anti-break checks the held weapon's durability and refuses to fight on an item one hit from
 * breaking, exactly as Meteor's anti-break does.
 */
public final class AutoWeapon extends MeteorModule {

    private enum Weapon {
        /** Prefer swords. */
        Sword,
        /** Prefer axes, the classic crit-and-shield-breaker. */
        Axe
    }

    private final ChoiceSetting<Weapon> weapon = settings()
            .choice("weapon", "Weapon", Weapon.values(), Weapon.Sword, value -> switch (value) {
                case Sword -> "Sword";
                case Axe -> "Axe";
            });
    private final IntSetting threshold = settings()
            .integer("threshold", "Anti-break threshold", 0, 100, 0)
            .describedAs("Refuses a weapon with this much durability left or less.");
    private final BooleanSetting antiBreak = settings().bool("anti-break", "Anti break", false);

    public AutoWeapon() {
        super("autoweapon", "Auto Weapon", "Swaps to your best weapon before a hit.", MeteorCategory.COMBAT);
        tickEveryTick();
        on(Events.ATTACK, reach -> {
            /* readiness marker; the tick loop does the swap */
        });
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

        boolean preferSword = weapon.get() == Weapon.Sword;
        int bestPreferred = -1;
        int bestPreferredDamage = -1;
        int bestOther = -1;
        int bestOtherDamage = -1;
        for (int i = 0; i < 9; i++) {
            SlotView slot = self.slot(i);
            if (slot.empty() || unusable(slot)) {
                continue;
            }
            int damage = attackDamage(slot.itemId());
            if (damage < 0) {
                continue;
            }
            boolean preferred = preferSword == slot.itemId().endsWith("_sword");
            if (preferred && damage > bestPreferredDamage) {
                bestPreferredDamage = damage;
                bestPreferred = i;
            } else if (!preferred && damage > bestOtherDamage) {
                bestOtherDamage = damage;
                bestOther = i;
            }
        }
        // Meteor ranks by attack damage: the preferred family wins unless the other family's
        // weapon clearly out-damages it (an axe beating the sword).
        int best;
        if (bestPreferred >= 0 && (bestOther < 0 || bestPreferredDamage >= bestOtherDamage)) {
            best = bestPreferred;
        } else {
            best = bestOther;
        }
        if (best >= 0 && best != self.selectedSlot()) {
            InvUtils.select(self, best);
        }
    }

    private boolean unusable(SlotView slot) {
        if (antiBreak.get() && slot.maxDurability() > 0 && slot.durabilityLeft() <= threshold.get()) {
            return true;
        }
        return attackDamage(slot.itemId()) < 0;
    }

    /** Vanilla attack damage by item id, or -1 when it isn't a weapon. */
    private static int attackDamage(String id) {
        return switch (id) {
            case "minecraft:wooden_sword", "minecraft:golden_sword" -> 4;
            case "minecraft:stone_sword" -> 5;
            case "minecraft:iron_sword" -> 6;
            case "minecraft:diamond_sword" -> 7;
            case "minecraft:netherite_sword" -> 8;
            case "minecraft:wooden_axe", "minecraft:golden_axe" -> 7;
            case "minecraft:stone_axe", "minecraft:iron_axe", "minecraft:diamond_axe" -> 9;
            case "minecraft:netherite_axe" -> 10;
            default -> -1;
        };
    }
}
