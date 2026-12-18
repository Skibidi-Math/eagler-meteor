package meteorport.features.chestswap;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.SlotView;

/**
 * ChestSwap: automatically swaps between a chestplate and an elytra.
 *
 * <p>Toggling the module swaps the chest slot: an elytra on means the best chestplate comes on
 * (the preference setting picks diamond, netherite, or one first), anything else means the elytra
 * does. With stay-on the module keeps running and swaps on every toggle instead of turning off,
 * exactly Meteor's behaviour; close-inventory sends the inventory close after the swap.
 *
 * <p>Known gap against Meteor 1:1: Meteor sends the container-close packet itself; the port asks
 * the facade to close any open screen, which covers the common case and does nothing when no
 * screen is open.
 */
public final class ChestSwap extends MeteorModule {

    private static final String ELYTRA = "minecraft:elytra";
    private static final int CHEST_SLOT = 38;

    private enum Chestplate {
        Diamond,
        Netherite,
        PreferDiamond,
        PreferNetherite
    }

    private final ChoiceSetting<Chestplate> chestplate = settings()
            .choice("chestplate", "Chestplate", Chestplate.values(), Chestplate.PreferNetherite, mode -> switch (mode) {
                case Diamond -> "Diamond";
                case Netherite -> "Netherite";
                case PreferDiamond -> "Prefer diamond";
                case PreferNetherite -> "Prefer netherite";
            });
    private final BooleanSetting stayOn =
            settings().bool("stay-on", "Stay on", false).describedAs("Stays on and activates when you turn it off.");
    private final BooleanSetting closeInventory = settings().bool("close-inventory", "Close inventory", true);

    /** Set when the module acts like a button and turns itself off next tick. */
    private boolean pendingOff;

    public ChestSwap() {
        super(
                "chestswap",
                "Chest Swap",
                "Automatically swaps between a chestplate and an elytra.",
                MeteorCategory.PLAYER);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        pendingOff = false;
        MeteorGame game = meteor();
        if (game != null && game.self() != null) {
            swap(game.self());
            if (!stayOn.get()) {
                pendingOff = true;
            }
        }
    }

    @Override
    protected void onDisable() {
        if (stayOn.get()) {
            MeteorGame game = meteor();
            if (game != null && game.self() != null) {
                swap(game.self());
            }
        }
    }

    @Override
    protected void onTick() {
        if (pendingOff) {
            pendingOff = false;
            setEnabled(false);
        }
    }

    private void swap(SelfView self) {
        SlotView chest = self.slot(CHEST_SLOT);
        if (!chest.empty() && chest.itemId().equals(ELYTRA)) {
            equipChestplate(self);
        } else if (!chest.empty() && chest.itemId().endsWith("_chestplate")) {
            equipElytra(self);
        } else if (!equipChestplate(self)) {
            equipElytra(self);
        }
    }

    private boolean equipChestplate(SelfView self) {
        int bestSlot = -1;
        for (int i = 0; i < 36; i++) {
            SlotView stack = self.slot(i);
            if (stack.empty() || !stack.itemId().endsWith("_chestplate")) {
                continue;
            }
            boolean diamond = stack.itemId().equals("minecraft:diamond_chestplate");
            boolean netherite = stack.itemId().equals("minecraft:netherite_chestplate");
            switch (chestplate.get()) {
                case Diamond -> {
                    if (diamond) {
                        return equip(self, i);
                    }
                }
                case Netherite -> {
                    if (netherite) {
                        return equip(self, i);
                    }
                }
                case PreferDiamond -> {
                    if (diamond) {
                        return equip(self, i);
                    }
                    if (netherite) {
                        bestSlot = i;
                    }
                }
                case PreferNetherite -> {
                    if (netherite) {
                        return equip(self, i);
                    }
                    if (diamond) {
                        bestSlot = i;
                    }
                }
            }
        }
        return bestSlot != -1 && equip(self, bestSlot);
    }

    private void equipElytra(SelfView self) {
        for (int i = 0; i < 36; i++) {
            if (!self.slot(i).empty() && self.slot(i).itemId().equals(ELYTRA)) {
                equip(self, i);
                return;
            }
        }
    }

    private boolean equip(SelfView self, int slot) {
        self.swapSlots(slot, CHEST_SLOT);
        if (closeInventory.get()) {
            self.closeScreen();
        }
        return true;
    }
}
