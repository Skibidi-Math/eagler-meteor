package meteorport.features.offhand;

import incari.framework.event.ClickListener;
import incari.framework.event.Events;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.IntSetting;
import java.util.Set;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.SlotView;
import meteorport.util.InvUtils;

/**
 * Offhand: holds the item you choose in your offhand, Meteor's Offhand.
 *
 * <p>Every tick the module checks what should sit in the offhand: the chosen item, an enchanted
 * golden apple the instant you right-click while holding a sword, or a potion the same way — and
 * swaps one in from your inventory once the switch delay has passed. While a totem can save you,
 * the offhand locks onto a totem instead: your health plus absorption, minus what a fall can still
 * take, under the threshold. The totem count is read every tick so the info line stays honest.
 *
 * <p>Known gaps against Meteor 1:1: the explosion half of Meteor's damage prediction reads
 * incoming explosion packets, which the facade can't see yet (the knockback hook's explosion side
 * plus the armor read, docs/meteor/PATCHES.md P-25), so only falls are predicted, from the fall
 * distance. The elytra toggle waits on the gliding flag read (P-17) and does nothing until then.
 * Meteor asks AutoTotem whether it has locked the offhand before a swap; the port has no
 * cross-module reads, so the swap goes ahead. Meteor also recomputes its right-click latch on
 * every press — the port does the same on the CLICK channel, which only fires with no screen
 * open, exactly the guard Meteor applies.
 */
public final class Offhand extends MeteorModule {

    /** Items the module could put on your offhand. */
    private enum Item {
        EGap("minecraft:enchanted_golden_apple", "Enchanted golden apple"),
        Gap("minecraft:golden_apple", "Golden apple"),
        Crystal("minecraft:end_crystal", "End crystal"),
        Totem("minecraft:totem_of_undying", "Totem of undying"),
        Shield("minecraft:shield", "Shield"),
        Potion("minecraft:potion", "Potion");

        final String id;
        final String label;

        Item(String id, String label) {
            this.id = id;
            this.label = label;
        }
    }

    private static final String TOTEM = "minecraft:totem_of_undying";
    private static final int OFFHAND = 40;
    private static final int MAX_SLOT = 40;

    /** Meteor's sword tag, as full ids. */
    private static final Set<String> SWORDS = Set.of(
            "minecraft:wooden_sword",
            "minecraft:stone_sword",
            "minecraft:iron_sword",
            "minecraft:golden_sword",
            "minecraft:diamond_sword",
            "minecraft:netherite_sword");

    /** Meteor's axe tag, as full ids. */
    private static final Set<String> AXES = Set.of(
            "minecraft:wooden_axe",
            "minecraft:stone_axe",
            "minecraft:iron_axe",
            "minecraft:golden_axe",
            "minecraft:diamond_axe",
            "minecraft:netherite_axe");

    /** What a usable main hand is: right-clicking these means the click, not a swing. */
    private static final Set<String> USABLE = Set.of(
            "minecraft:bow",
            "minecraft:trident",
            "minecraft:crossbow");

    private final ChoiceSetting<Item> item =
            settings().choice("item", "Item", Item.values(), Item.Crystal, value -> value.label);
    private final IntSetting delay = settings()
            .integer("item-switch-delay", "Item switch delay", 0, 20, 0)
            .describedAs("Ticks between slot movements.");
    private final BooleanSetting hotbar =
            settings().bool("hotbar", "Hotbar", false).describedAs("Take items from the hotbar too.");
    private final BooleanSetting rightGapple = settings()
            .bool("right-gapple", "Right gapple", false)
            .describedAs("Switch to an enchanted golden apple while holding right click.");
    private final BooleanSetting swordGapple = settings()
            .bool("sword-gapple", "Sword gapple", false)
            .describedAs("Right-click gapples only while holding a sword.");
    private final BooleanSetting alwaysSwordGap = settings()
            .bool("always-gap-on-sword", "Always gap on sword", false)
            .describedAs("Hold an enchanted golden apple whenever you hold a sword.");
    private final BooleanSetting alwaysPot = settings()
            .bool("always-pot-on-sword", "Always pot on sword", false)
            .describedAs("Hold a potion whenever you hold a sword or an axe.");
    private final BooleanSetting potionClick = settings()
            .bool("sword-pot", "Sword pot", false)
            .describedAs("Switch to a potion while holding a sword and right clicking.");
    private final IntSetting minHealth = settings()
            .integer("min-health", "Min health", 0, 36, 10)
            .describedAs("Lock a totem below this much health.");
    @SuppressWarnings("UnusedVariable") // waits on the gliding flag read, P-17
    private final BooleanSetting elytra = settings()
            .bool("elytra", "Elytra", false)
            .describedAs("Always hold a totem while gliding (waits on the gliding flag read).");
    private final BooleanSetting falling = settings()
            .bool("falling", "Falling", false)
            .describedAs("Lock a totem when a fall from here could kill you.");
    @SuppressWarnings("UnusedVariable") // waits on the explosion packet read, P-25
    private final BooleanSetting explosion = settings()
            .bool("explosion", "Explosion", true)
            .describedAs("Lock a totem when an explosion could kill you (waits on the packet read).");

    /** Whether a right click is in flight: recomputed on every press, as Meteor does. */
    private boolean clicking;
    private boolean warned;
    private int ticks;
    private int totems;

    public Offhand() {
        super("offhand", "Offhand", "Allows you to hold specified items in your offhand.", MeteorCategory.COMBAT);
        tickEveryTick();
        on(Events.CLICK, this::onClick);
    }

    @Override
    protected void onEnable() {
        ticks = 0;
        warned = false;
        clicking = false;
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead()) {
            clicking = false;
            return;
        }

        totems = count(self, TOTEM);
        boolean locked = false;
        if (totems <= 0) {
            ticks++;
        } else if (ticks > delay.get()) {
            locked = totemLock(self);
            if (locked && !self.slot(OFFHAND).isTotem()) {
                // 0..39: the offhand itself is excluded, the isTotem check above covered it.
                int totemSlot = InvUtils.find(self, 0, OFFHAND, TOTEM);
                if (totemSlot >= 0) {
                    self.swapSlots(totemSlot, OFFHAND);
                }
            }
            ticks = 0;
            return;
        } else {
            ticks++;
        }

        // Returns to the chosen item unless a sword habit or a click overrides it.
        Item wanted = item.get();
        SlotView mainHand = self.slot(self.selectedSlot());
        boolean sword = SWORDS.contains(mainHand.itemId());
        if (rightGapple.get()) {
            if (!locked && (!swordGapple.get() || sword) && clicking) {
                wanted = Item.EGap;
            }
        } else if ((sword || AXES.contains(mainHand.itemId())) && alwaysSwordGap.get()) {
            wanted = Item.EGap;
        } else if (potionClick.get()) {
            if (!locked && sword && clicking) {
                wanted = Item.Potion;
            }
        } else if ((sword || AXES.contains(mainHand.itemId())) && alwaysPot.get()) {
            wanted = Item.Potion;
        }

        SlotView offhand = self.slot(OFFHAND);
        if (!offhand.itemId().equals(wanted.id)) {
            if (ticks >= delay.get() && !locked) {
                int from = hotbar.get()
                        ? InvUtils.find(self, 0, 36, wanted.id)
                        : InvUtils.find(self, 9, 36, wanted.id);
                if (from < 0) {
                    if (!warned) {
                        warning("Chosen item not found.");
                        warned = true;
                    }
                } else if (from != OFFHAND && (clicking || offhand.empty())) {
                    self.swapSlots(from, OFFHAND);
                    warned = false;
                }
                ticks = 0;
                return;
            }
            ticks++;
        }
    }

    /** Meteor's click latch: pressed right, with no screen open and nothing usable in hand. */
    private void onClick(int button) {
        MeteorGame game = meteor();
        if (game == null) {
            clicking = false;
            return;
        }
        SelfView self = game.self();
        if (self == null) {
            clicking = false;
            return;
        }
        SlotView held = self.slot(self.selectedSlot());
        clicking = button == ClickListener.RIGHT && !USABLE.contains(held.itemId()) && !held.isFood();
    }

    /**
     * Whether a totem must be held: your health plus absorption, minus what a fall from here can
     * still take, under the threshold. The explosion half waits on the explosion packet read (P-25)
     * and the elytra half on the gliding flag read (P-17); neither predicts anything yet.
     */
    private boolean totemLock(SelfView self) {
        float reduction = 0;
        if (falling.get()) {
            reduction = Math.max(0, self.fallDistance() - 3);
        }
        return self.health() + self.absorption() - reduction <= minHealth.get();
    }

    /** How many of `itemId` the whole inventory carries, offhand included. */
    private static int count(SelfView self, String itemId) {
        int n = 0;
        for (int i = 0; i <= MAX_SLOT; i++) {
            SlotView slot = self.slot(i);
            if (slot.itemId().equals(itemId)) {
                n += slot.count();
            }
        }
        return n;
    }

    /** The totem count, for tests and the info line. */
    public int totems() {
        return totems;
    }
}
