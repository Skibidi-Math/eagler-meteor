package meteorport.features.middleclickextra;

import incari.framework.event.Events;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.StringSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.util.FriendSystem;
import meteorport.util.InvUtils;

/**
 * MiddleClickExtra: perform various actions when you middle click.
 *
 * <p>A middle click with no screen open picks the mode's item out of the hotbar, selects it, and
 * uses it: the immediate modes (pearl, XP bottle, rocket, wind charge) use once and swap back when
 * the setting says; the holding modes (bow, gap, E-gap, chorus) keep using until the item is spent
 * or the hold ticks out. AddFriend turns the player under the crosshair into a friend (or removes
 * them), with the optional greeting message.
 *
 * <p>Known gaps against Meteor 1:1 (docs/meteor/PATCHES.md): Meteor holds the use key down and
 * watches the item-use events to stop at the bow's full power; the port times the hold (P-28
 * item-use state). Quick swap's single-packet inventory trick needs packet fields (P-42), so the
 * setting stands by and the module swaps the plain way. The middle click itself depends on the
 * framework's click event carrying button two (P-17 input). The message is a StringSetting until
 * text settings render.
 */
public final class MiddleClickExtra extends MeteorModule {

    private enum Mode {
        Pearl("minecraft:ender_pearl", true),
        XP("minecraft:experience_bottle", true),
        Rocket("minecraft:firework_rocket", true),
        WindCharge("minecraft:wind_charge", true),
        Bow("minecraft:bow", false),
        Gap("minecraft:golden_apple", false),
        EGap("minecraft:enchanted_golden_apple", false),
        Chorus("minecraft:chorus_fruit", false),
        AddFriend("", true);

        private final String itemId;
        private final boolean immediate;

        Mode(String itemId, boolean immediate) {
            this.itemId = itemId;
            this.immediate = immediate;
        }
    }

    private final ChoiceSetting<Mode> mode = settings()
            .choice("mode", "Mode", Mode.values(), Mode.Pearl, value -> switch (value) {
                case Pearl -> "Pearl";
                case XP -> "XP";
                case Rocket -> "Rocket";
                case WindCharge -> "Wind charge";
                case Bow -> "Bow";
                case Gap -> "Gap";
                case EGap -> "EGap";
                case Chorus -> "Chorus";
                case AddFriend -> "Add friend";
            });
    private final BooleanSetting disableInCreative =
            settings().bool("disable-in-creative", "Disable in creative", true);
    private final BooleanSetting swapBack = settings().bool("swap-back", "Swap back", false);
    private final BooleanSetting notify = settings()
            .bool("notify", "Notify", true)
            .describedAs("Tells you when the hotbar has no item for the mode.");
    private final BooleanSetting message = settings()
            .bool("send-message", "Send message", false)
            .describedAs("Sends a message when you add a player as a friend.");
    private final StringSetting friendMessage = settings()
            .add(new StringSetting("message-to-send", "Message to send", "/msg %player I just friended you on Meteor."))
            .describedAs("%player becomes the player's name.");

    private boolean isUsing;
    private int usingSlot = -1;
    private int prevSlot = -1;
    private int holdTicksLeft;

    public MiddleClickExtra() {
        super(
                "middleclickextra",
                "Middle Click Extra",
                "Perform various actions when you middle click.",
                MeteorCategory.PLAYER);
        on(Events.CLICK, this::onClick);
        tickEveryTick();
    }

    @Override
    protected void onDisable() {
        stop(false);
    }

    private void onClick(int button) {
        if (button != 2) {
            return;
        }
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead() || !self.openScreen().isEmpty()) {
            return;
        }
        if (disableInCreative.get() && "creative".equals(self.gameMode())) {
            return;
        }

        if (mode.get() == Mode.AddFriend) {
            toggleFriend(game, self);
            return;
        }

        int slot = InvUtils.findHotbar(self, mode.get().itemId);
        if (slot == -1) {
            if (notify.get()) {
                warning("Unable to find specified item.");
            }
            return;
        }
        prevSlot = self.selectedSlot();
        usingSlot = slot;
        if (slot != prevSlot) {
            self.setSelectedSlot(slot);
        }
        if (mode.get().immediate) {
            self.useItem();
            stop(false);
        } else {
            isUsing = true;
            holdTicksLeft = mode.get() == Mode.Bow ? 20 : 60;
        }
    }

    private void toggleFriend(MeteorGame game, SelfView self) {
        var hit = self.raycast(4.5f);
        if (!"entity".equals(hit.kind()) || hit.entityId() < 0) {
            return;
        }
        EntityView entity = game.entity(hit.entityId());
        if (entity == null || !entity.isPlayer()) {
            return;
        }
        if (FriendSystem.isFriend(entity.name())) {
            FriendSystem.remove(entity.name());
            info("Removed " + entity.name() + " from friends");
        } else {
            FriendSystem.add(entity.name());
            info("Added " + entity.name() + " to friends");
            if (message.get()) {
                game.sendChat(friendMessage.get().replace("%player", entity.name()));
            }
        }
    }

    @Override
    protected void onTick() {
        if (!isUsing) {
            return;
        }
        MeteorGame game = meteor();
        if (game == null) {
            stop(true);
            return;
        }
        SelfView self = game.self();
        if (self == null || self.slot(usingSlot).empty() || --holdTicksLeft <= 0) {
            stop(false);
            return;
        }
        if (usingSlot != self.selectedSlot()) {
            stop(false);
            return;
        }
        self.useItem();
    }

    private void stop(boolean cancelled) {
        if (!isUsing) {
            return;
        }
        isUsing = false;
        MeteorGame game = meteor();
        if (game == null || game.self() == null) {
            return;
        }
        SelfView self = game.self();
        if (swapBack.get() && !cancelled && prevSlot >= 0 && prevSlot != usingSlot) {
            self.setSelectedSlot(prevSlot);
        }
        usingSlot = -1;
        prevSlot = -1;
    }
}
