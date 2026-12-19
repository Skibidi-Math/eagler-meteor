package meteorport.features.offhand;

import incari.framework.event.ClickListener;
import incari.framework.event.Events;
import incari.framework.lang.Lang;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.FloatSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.SlotView;
import meteorport.util.InvUtils;

/**
 * Offhand: allows you to hold specified items in your offhand, Meteor's Offhand.
 *
 * <p>The chosen item is kept in the offhand, swapped in from the main inventory (or the hotbar
 * with the {@code hotbar} toggle) and spaced by the switch delay. A totem is locked in instead
 * when your health plus absorption drops under the threshold, or while you fly on an elytra, and
 * the gapple and potion toggles put a god apple or a potion there on a right click or while you
 * carry a sword or axe.
 *
 * <p>Known gaps against Meteor 1:1: Meteor subtracts predicted explosion and fall damage from
 * your health before the threshold check, which needs the damage-prediction hooks
 * (docs/meteor/PATCHES.md, P-09 and P-25) - {@code explosion} and {@code falling} are kept for
 * Meteor-compatible profiles and the lock reads the raw health; the Auto Totem lock check can't
 * reach the other module; and whether the player is using an item isn't readable (P-17), so the
 * right-click check only excludes usable held items by id.
 */
public final class Offhand extends MeteorModule {

    /** The items the module could put on your offhand, Meteor's Item enum. */
    private enum Item {
        /** An enchanted golden apple. */
        EGap("minecraft:enchanted_golden_apple"),
        /** A golden apple. */
        Gap("minecraft:golden_apple"),
        /** An end crystal. */
        Crystal("minecraft:end_crystal"),
        /** A totem of undying. */
        Totem("minecraft:totem_of_undying"),
        /** A shield. */
        Shield("minecraft:shield"),
        /** A potion. */
        Potion("minecraft:potion");

        final String itemId;

        Item(String itemId) {
            this.itemId = itemId;
        }
    }

    private static final String TOTEM = "minecraft:totem_of_undying";
    private static final int OFFHAND = 40;
    private static final int CHEST_SLOT = 38;

    private final ChoiceSetting<Item> preferred = settings()
            .choice("item", "Item", Item.values(), Item.Crystal, value -> switch (value) {
                case EGap -> "Enchanted golden apple";
                case Gap -> "Golden apple";
                case Crystal -> "End crystal";
                case Totem -> "Totem";
                case Shield -> "Shield";
                case Potion -> "Potion";
            });
    private final IntSetting delayTicks = settings()
            .integer("item-switch-delay", "Item switch delay", 0, 20, 0)
            .describedAs("The delay in ticks between slot movements.");
    private final BooleanSetting hotbar =
            settings().bool("hotbar", "Hotbar", false).describedAs("Whether to use items from your hotbar.");
    private final BooleanSetting rightGapple = settings()
            .bool("right-gapple", "Right gapple", false)
            .describedAs("Will switch to a gapple when holding right click.");
    private final BooleanSetting swordGapple = settings()
            .bool("sword-gapple", "Sword gapple", false)
            .describedAs("Will switch to a gapple when holding a sword and right click.")
            .visibleWhen(rightGapple::get);
    private final BooleanSetting alwaysSwordGap = settings()
            .bool("always-gap-on-sword", "Always gap on sword", false)
            .describedAs("Holds an enchanted golden apple when you are holding a sword.")
            .visibleWhen(() -> !rightGapple.get());
    private final BooleanSetting alwaysPot = settings()
            .bool("always-pot-on-sword", "Always pot on sword", false)
            .describedAs("Will switch to a potion when holding a sword.")
            .visibleWhen(() -> !rightGapple.get() && !alwaysSwordGap.get());
    private final BooleanSetting potionClick = settings()
            .bool("sword-pot", "Sword pot", false)
            .describedAs("Will switch to a potion when holding a sword and right click.")
            .visibleWhen(() -> !rightGapple.get() && !alwaysPot.get() && !alwaysSwordGap.get());

    private final FloatSetting minHealth = settings()
            .decimal("min-health", "Min health", 0, 36, 0.5f, 10)
            .describedAs("Will hold a totem when below this amount of health.");
    private final BooleanSetting elytra = settings()
            .bool("elytra", "Elytra", false)
            .describedAs("Will always hold a totem while flying with an elytra.");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the prediction needs the damage hooks, P-09 and P-25.
    private final BooleanSetting falling = settings()
            .bool("falling", "Falling", false)
            .describedAs("Will hold a totem if fall damage could kill you.");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the prediction needs the damage hooks, P-09 and P-25.
    private final BooleanSetting explosion = settings()
            .bool("explosion", "Explosion", true)
            .describedAs("Will hold a totem when explosion damage could kill you.");

    private boolean isClicking;
    private boolean sentMessage;
    private Item currentItem;
    private boolean locked;
    private int totems;
    private int ticks;

    public Offhand() {
        super("offhand", "Offhand", "Allows you to hold specified items in your offhand.", MeteorCategory.COMBAT);
        tickEveryTick();
        on(Events.CLICK, this::onClick);
    }

    @Override
    protected void onEnable() {
        ticks = 0;
        sentMessage = false;
        isClicking = false;
        currentItem = preferred.get();
        locked = false;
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

        totems = countTotems(self);

        if (totems <= 0) {
            locked = false;
        } else if (ticks > delayTicks.get()) {
            // Meteor subtracts the predicted explosion and fall damage here; the port reads the
            // raw health until the damage hooks land (P-09, P-25).
            boolean low = self.health() + self.absorption() <= minHealth.get();
            boolean ely = elytra.get() && gliding(self);
            locked = low || ely;

            if (locked && !TOTEM.equals(self.slot(OFFHAND).itemId())) {
                int slot = InvUtils.find(self, 0, OFFHAND, TOTEM);
                if (slot >= 0) {
                    self.swapSlots(slot, OFFHAND);
                }
            }

            ticks = 0;
            return;
        }
        ticks++;

        // Returns to the original item, then the sword and click overrides, Meteor's order.
        currentItem = preferred.get();
        if (rightGapple.get()) {
            if (!locked && isClicking && (!swordGapple.get() || holdingSword(self))) {
                currentItem = Item.EGap;
            }
        } else if (holdingSwordOrAxe(self) && alwaysSwordGap.get()) {
            currentItem = Item.EGap;
        } else if (potionClick.get()) {
            if (!locked && holdingSword(self) && isClicking) {
                currentItem = Item.Potion;
            }
        } else if (holdingSwordOrAxe(self) && alwaysPot.get()) {
            currentItem = Item.Potion;
        } else {
            currentItem = preferred.get();
        }

        // Checking the offhand item.
        if (!self.slot(OFFHAND).itemId().equals(currentItem.itemId)) {
            if (ticks >= delayTicks.get()) {
                if (!locked) {
                    int from = hotbar.get() ? 0 : 9;
                    int slot = InvUtils.find(self, from, OFFHAND, currentItem.itemId);
                    if (slot < 0) {
                        if (!sentMessage) {
                            warning(Lang.tr("Chosen item not found."));
                            sentMessage = true;
                        }
                    } else {
                        self.swapSlots(slot, OFFHAND);
                        sentMessage = false;
                    }
                    ticks = 0;
                    return;
                }
                ticks++;
            }
        }
    }

    /** Tracks right clicks with nothing on screen, Meteor's mouse handler. */
    private void onClick(int button) {
        if (button != ClickListener.RIGHT) {
            isClicking = false;
            return;
        }
        MeteorGame game = meteor();
        if (game == null) {
            isClicking = false;
            return;
        }
        SelfView self = game.self();
        isClicking = self != null && self.openScreen().isEmpty() && !usableItem(self);
    }

    /** Bow, trident, crossbow or food: what Meteor leaves alone on a right click. */
    private static boolean usableItem(SelfView self) {
        String held = self.heldItemId();
        if (held.equals("minecraft:bow") || held.equals("minecraft:trident") || held.equals("minecraft:crossbow")) {
            return true;
        }
        SlotView slot = self.slot(self.selectedSlot());
        return slot.isFood();
    }

    private static boolean holdingSword(SelfView self) {
        return self.heldItemId().endsWith("_sword");
    }

    private static boolean holdingSwordOrAxe(SelfView self) {
        String held = self.heldItemId();
        return held.endsWith("_sword") || held.endsWith("_axe");
    }

    /** Elytra flight inferred: an elytra on the chest while airborne (the gliding flag is P-17). */
    private static boolean gliding(SelfView self) {
        return "minecraft:elytra".equals(self.slot(CHEST_SLOT).itemId()) && !self.onGround();
    }

    private static int countTotems(SelfView self) {
        int count = 0;
        for (int i = 0; i < OFFHAND; i++) {
            if (self.slot(i).itemId().equals(TOTEM)) {
                count++;
            }
        }
        return count;
    }
}
