package meteorport.features.autoarmor;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.SlotView;

/**
 * Auto Armor: equips your best armor pieces from the inventory, Meteor's armor manager.
 *
 * <p>Each tick (after the swap delay) it scores every armor piece you carry by its protection
 * enchantments - triple weight on the preferred type, with blast protection forced onto leggings
 * when that option is on - compares each piece against what you wear (binding curse and your
 * elytra keep their slot), and swaps the better one in, one piece per delay window. Anti-break
 * pulls pieces about to break out into an empty slot before anything else; avoided enchantments
 * (binding curse, frost walker) are never equipped.
 *
 * <p>Known gap: armor points and toughness live in the item's attribute modifiers, which the
 * slot view does not expose (hook P-31's data-component access), so the score ranks by
 * enchantments alone; among same-material pieces that is exactly Meteor's order, across
 * materials it can differ by the material's base armor.
 */
public final class AutoArmor extends MeteorModule {

    private enum Protection {
        Plain,
        Blast,
        Fire,
        Projectile
    }

    private static final int FEET = 36;
    private static final int LEGS = 37;
    private static final int CHEST = 38;
    private static final int HEAD = 39;

    private final ChoiceSetting<Protection> preferredProtection = settings()
            .choice(
                    "preferred-protection",
                    "Preferred protection",
                    Protection.values(),
                    Protection.Plain,
                    value -> switch (value) {
                        case Plain -> "Protection";
                        case Blast -> "Blast protection";
                        case Fire -> "Fire protection";
                        case Projectile -> "Projectile protection";
                    });
    private final IntSetting delay = settings().integer("swap-delay", "Swap delay (ticks)", 0, 5, 1);
    private final BooleanSetting blastLeggings = settings().bool("blast-prot-leggings", "Blast prot leggings", true);
    private final BooleanSetting antiBreak = settings().bool("anti-break", "Anti break", false);
    private final BooleanSetting ignoreElytra = settings().bool("ignore-elytra", "Ignore elytra", true);
    private final BooleanSetting avoidBindingCurse =
            settings().bool("avoid-binding-curse", "Avoid binding curse", true);
    private final BooleanSetting avoidFrostWalker = settings().bool("avoid-frost-walker", "Avoid frost walker", true);

    private int timer;

    public AutoArmor() {
        super("autoarmor", "Auto Armor", "Automatically equips armor.", MeteorCategory.COMBAT);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        timer = 0;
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
        if (timer > 0) {
            timer--;
            return;
        }

        // Pieces: index 0 feet, 1 legs, 2 chest, 3 head. bestScore is the best candidate's score.
        int[] armorSlots = {FEET, LEGS, CHEST, HEAD};
        int[] bestSlot = {-1, -1, -1, -1};
        int[] bestScore = {-1, -1, -1, -1};
        int[] currentScore = {-1, -1, -1, -1};
        int[] currentDurability = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE};

        for (int i = 0; i < 36; i++) {
            SlotView item = self.slot(i);
            if (item.empty()) {
                continue;
            }
            int piece = pieceOf(item.itemId());
            if (piece < 0) {
                continue;
            }
            if (antiBreak.get() && item.maxDurability() > 0 && item.durabilityLeft() <= 10) {
                continue;
            }
            if (avoidBindingCurse.get() && enchLevel(item.enchantments(), "minecraft:binding_curse") > 0) {
                continue;
            }
            if (avoidFrostWalker.get() && enchLevel(item.enchantments(), "minecraft:frost_walker") > 0) {
                continue;
            }
            int score = score(item);
            if (score > bestScore[piece]) {
                bestScore[piece] = score;
                bestSlot[piece] = i;
            }
        }

        int[] sortScore = new int[4];
        for (int piece = 0; piece < 4; piece++) {
            SlotView worn = self.slot(armorSlots[piece]);
            if (piece == 2 && ignoreElytra.get() && worn.itemId().equals("minecraft:elytra")) {
                currentScore[piece] = Integer.MAX_VALUE;
                sortScore[piece] = bestScore[piece];
                continue;
            }
            if (enchLevel(worn.enchantments(), "minecraft:binding_curse") > 0) {
                currentScore[piece] = Integer.MAX_VALUE;
                sortScore[piece] = bestScore[piece];
                continue;
            }
            int score = worn.empty()
                    ? -1
                    : score(worn)
                            - (avoidBindingCurse.get()
                                    ? 2 * enchLevel(worn.enchantments(), "minecraft:binding_curse")
                                    : 0)
                            - (avoidFrostWalker.get()
                                    ? 2 * enchLevel(worn.enchantments(), "minecraft:frost_walker")
                                    : 0);
            currentScore[piece] = score;
            if (!worn.empty() && worn.maxDurability() > 0) {
                currentDurability[piece] = worn.durabilityLeft();
            }
            sortScore[piece] = antiBreak.get() && currentDurability[piece] <= 10 ? -1 : bestScore[piece];
        }

        // Meteor's order: pieces with something to gain (or a broken piece) first.
        for (int a = 0; a < 4; a++) {
            for (int b = a + 1; b < 4; b++) {
                if (sortScore[b] < sortScore[a]) {
                    swap(sortScore, a, b);
                    swap(bestSlot, a, b);
                    swap(bestScore, a, b);
                    swap(currentScore, a, b);
                    swap(currentDurability, a, b);
                    swap(armorSlots, a, b);
                }
            }
        }

        for (int piece = 0; piece < 4; piece++) {
            if (currentScore[piece] == Integer.MAX_VALUE) {
                continue;
            }
            if (bestScore[piece] > currentScore[piece] && bestSlot[piece] >= 0) {
                self.swapSlots(bestSlot[piece], armorSlots[piece]);
                timer = delay.get();
                return;
            }
            if (antiBreak.get() && currentDurability[piece] <= 10) {
                for (int i = 0; i < 36; i++) {
                    if (self.slot(i).empty()) {
                        self.swapSlots(armorSlots[piece], i);
                        timer = delay.get();
                        return;
                    }
                }
            }
        }
    }

    /** Meteor's score: preferred protection tripled, then the other enchants, then the material. */
    private int score(SlotView item) {
        String ench = item.enchantments();
        int score = 0;
        String preferred =
                switch (preferredProtection.get()) {
                    case Plain -> "minecraft:protection";
                    case Blast -> "minecraft:blast_protection";
                    case Fire -> "minecraft:fire_protection";
                    case Projectile -> "minecraft:projectile_protection";
                };
        if (blastLeggings.get() && item.itemId().endsWith("_leggings")) {
            preferred = "minecraft:blast_protection";
        }
        score += 3 * enchLevel(ench, preferred);
        score += enchLevel(ench, "minecraft:protection");
        score += enchLevel(ench, "minecraft:blast_protection");
        score += enchLevel(ench, "minecraft:fire_protection");
        score += enchLevel(ench, "minecraft:projectile_protection");
        score += enchLevel(ench, "minecraft:unbreaking");
        score += 2 * enchLevel(ench, "minecraft:mending");
        score += 10 * materialRank(item.itemId());
        return score;
    }

    /**
     * The material's fixed rank, since attribute values aren't on the slot view: netherite, then
     * diamond, iron, golden, chainmail, leather, turtle helmet in between diamond and iron.
     */
    private static int materialRank(String itemId) {
        if (itemId.startsWith("minecraft:netherite_")) {
            return 5;
        }
        if (itemId.equals("minecraft:turtle_helmet") || itemId.equals("minecraft:elytra")) {
            return 3;
        }
        if (itemId.startsWith("minecraft:diamond_")) {
            return 4;
        }
        if (itemId.startsWith("minecraft:iron_") || itemId.startsWith("minecraft:golden_")) {
            return 2;
        }
        if (itemId.startsWith("minecraft:chainmail_")) {
            return 1;
        }
        return 0;
    }

    private static int pieceOf(String itemId) {
        if (itemId.endsWith("_boots")) {
            return 0;
        }
        if (itemId.endsWith("_leggings")) {
            return 1;
        }
        if (itemId.endsWith("_chestplate") || itemId.equals("minecraft:elytra")) {
            return 2;
        }
        if (itemId.endsWith("_helmet")) {
            return 3;
        }
        return -1;
    }

    /**
     * Reads an enchantment's level out of the slot view's comma separated "id level" list; 0 when
     * absent, 1 when the level cannot be parsed.
     */
    @SuppressWarnings("StringSplitter")
    private static int enchLevel(String enchantments, String id) {
        if (enchantments.isEmpty()) {
            return 0;
        }
        for (String token : enchantments.split(",")) {
            String entry = token.trim();
            if (!entry.contains(id)) {
                continue;
            }
            int space = entry.lastIndexOf(' ');
            if (space > 0) {
                try {
                    return Integer.parseInt(entry.substring(space + 1).trim());
                } catch (NumberFormatException ignored) {
                    return 1;
                }
            }
            return 1;
        }
        return 0;
    }

    private static void swap(int[] array, int a, int b) {
        int temp = array[a];
        array[a] = array[b];
        array[b] = temp;
    }
}
