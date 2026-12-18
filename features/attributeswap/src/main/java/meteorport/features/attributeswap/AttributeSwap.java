package meteorport.features.attributeswap;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.HitView;
import meteorport.game.SelfView;
import meteorport.util.InvUtils;

/**
 * Attribute Swap: swaps to a different hotbar slot the moment you attack, so the item that lands
 * the hit is not the item you fight with - Meteor's hit-and-switch module.
 *
 * <p>Simple mode switches to the target slot on every attack and, with swap back on, returns to
 * your original slot after the delay. Smart mode adds the shield breaker: when the entity under
 * your crosshair holds a shield, it swaps to an axe first, the classic disable. The original slot
 * is tracked by the module and restored exactly once.
 *
 * <p>Known gaps against Meteor's Smart mode: whether a target is actively blocking, their
 * effects, attributes and fall state are not exposed (hook P-17), so only the shield-breaker
 * check is ported; Meteor's swap-on-miss needs a miss event the framework does not fire (P-08),
 * and the per-weapon family gates are folded into one only-on-weapon toggle by item id.
 */
public final class AttributeSwap extends MeteorModule {

    private enum Mode {
        Simple,
        Smart
    }

    private final ChoiceSetting<Mode> mode = settings()
            .choice("mode", "Mode", Mode.values(), Mode.Simple, value -> switch (value) {
                case Simple -> "Simple";
                case Smart -> "Smart";
            });
    private final IntSetting targetSlot = settings()
            .integer("target-slot", "Target slot", 1, 9, 1)
            .describedAs("Hotbar slot to swap to, counted from 1.");
    private final BooleanSetting swapBack = settings().bool("swap-back", "Swap back", true);
    private final IntSetting swapBackDelay =
            settings().integer("swap-back-delay", "Swap back delay (ticks)", 0, 100, 2);
    private final BooleanSetting smartShieldBreak = settings()
            .bool("shield-breaker", "Shield breaker", true)
            .describedAs("Swaps to an axe when the target holds a shield.");
    private final BooleanSetting onlyOnWeapon = settings()
            .bool("only-on-weapon", "Only on weapon", false)
            .describedAs("Only swaps while holding a weapon family (Meteor's weapon toggles, as one).");

    private int previousSlot = -1;
    private int backTimer;

    public AttributeSwap() {
        super("attributeswap", "Attribute Swap", "Swaps to a target slot when you attack.", MeteorCategory.COMBAT);
        on(incari.framework.event.Events.ATTACK, this::onAttack);
        tickEveryTick();
    }

    @Override
    protected void onDisable() {
        restore();
    }

    private void onAttack(double reach) {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead()) {
            return;
        }
        if (onlyOnWeapon.get() && !holdingWeapon(self)) {
            return;
        }
        if (awaitingBack()) {
            return;
        }

        if (mode.get() == Mode.Smart && smartShieldBreak.get()) {
            EntityView target = crosshairTarget(game, self);
            if (target != null && target.heldItemId().endsWith("_shield")) {
                int axe = -1;
                for (int i = 0; i < 9; i++) {
                    if (self.slot(i).itemId().endsWith("_axe")) {
                        axe = i;
                        break;
                    }
                }
                if (axe >= 0) {
                    doSwap(self, axe);
                }
                return;
            }
        }
        doSwap(self, targetSlot.get() - 1);
    }

    @Override
    protected void onTick() {
        if (!awaitingBack()) {
            return;
        }
        if (backTimer > 0) {
            backTimer--;
            return;
        }
        restore();
    }

    private void doSwap(SelfView self, int slot) {
        if (slot < 0 || slot > 8 || slot == self.selectedSlot()) {
            return;
        }
        previousSlot = self.selectedSlot();
        InvUtils.select(self, slot);
        backTimer = swapBackDelay.get();
    }

    private void restore() {
        if (previousSlot < 0) {
            return;
        }
        MeteorGame game = meteor();
        if (game != null && game.self() != null) {
            InvUtils.select(game.self(), previousSlot);
        }
        previousSlot = -1;
        backTimer = 0;
    }

    private boolean awaitingBack() {
        return swapBack.get() && previousSlot >= 0;
    }

    private boolean holdingWeapon(SelfView self) {
        String id = self.heldItemId();
        return id.endsWith("_sword")
                || id.endsWith("_axe")
                || id.endsWith("_pickaxe")
                || id.endsWith("_shovel")
                || id.endsWith("_hoe")
                || id.equals("minecraft:mace")
                || id.equals("minecraft:trident");
    }

    private EntityView crosshairTarget(MeteorGame game, SelfView self) {
        HitView hit = self.raycast(4.5);
        if (!"entity".equals(hit.kind()) || hit.entityId() < 0) {
            return null;
        }
        EntityView entity = game.entity(hit.entityId());
        return entity == null || entity.dead() ? null : entity;
    }
}
