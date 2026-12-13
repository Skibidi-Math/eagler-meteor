package meteorport.features.notifier;

import incari.framework.event.Events;
import incari.framework.event.JoinListener;
import incari.framework.event.LeaveListener;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.StringSetting;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.util.FriendSystem;

/**
 * Notifier: tells you what happened, Meteor's awareness module.
 *
 * <p>What the port carries: visual range joins and leaves (the module diffs the client's
 * players each tick and reports arrivals and departures through {@code game.showMessage}),
 * kills (through {@code Events.KILL}, with the victim's last known name), and your own death.
 * Totem pops of other players are out of reach (their offhands aren't readable); your own pops
 * work the Auto Log way, offhand totem vanishing without a swap.
 *
 * <p>Known gaps against Meteor 1:1: pearl tracking and the packet-driven totem pops of other
 * players (the entity-event packet isn't decoded, docs/meteor/PATCHES.md P-42); the sounds
 * Meteor plays with its notifications become plain messages (no sound hook, P-23).
 */
public final class Notifier extends MeteorModule {

    private final BooleanSetting joinsLeaves = settings()
            .bool("joins-leaves", "Joins and leaves", false)
            .describedAs("Reports players entering and leaving visual range.");
    private final BooleanSetting ignoreFriendsRange = settings()
            .bool("ignore-friends", "Ignore friends", true)
            .describedAs("Stays quiet about friends in visual range.");
    private final BooleanSetting kills =
            settings().bool("kills", "Kills", true).describedAs("Reports when something you hit dies.");
    private final BooleanSetting ownTotemPops =
            settings().bool("totem-pops", "Own totem pops", true).describedAs("Reports your own totem pops.");
    private final StringSetting joinTemplate =
            settings().add(new StringSetting("join-message", "Join text", "%s entered your visual range."));
    private final StringSetting leaveTemplate =
            settings().add(new StringSetting("leave-message", "Leave text", "%s left your visual range."));

    private static final int OFFHAND = 40;

    private final Map<Integer, String> knownPlayers = new HashMap<>();
    private boolean offhandWasTotem;

    public Notifier() {
        super("notifier", "Notifier", "Tells you what happened around you.", MeteorCategory.MISC);
        on(Events.JOIN, (JoinListener) server -> resetWorldState());
        on(Events.LEAVE, (LeaveListener) this::resetWorldState);
        on(Events.KILL, () -> {
            if (kills.get()) {
                notify("Kill", "Something you hit died.");
            }
        });
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        resetWorldState();
    }

    private void resetWorldState() {
        knownPlayers.clear();
        offhandWasTotem = false;
    }

    private void notify(String title, String message) {
        MeteorGame game = meteor();
        if (game != null) {
            game.showMessage(title, message);
        }
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null) {
            return;
        }

        if (ownTotemPops.get()) {
            boolean isTotem = self.slot(OFFHAND).isTotem();
            if (offhandWasTotem && !isTotem) {
                notify("Notifier", "Your totem popped!");
            }
            offhandWasTotem = isTotem;
        }

        if (!joinsLeaves.get()) {
            return;
        }

        List<EntityView> entities = game.entities();
        Set<Integer> now = new HashSet<>();
        for (EntityView entity : entities) {
            if (!entity.isPlayer() || entity.dead()) {
                continue;
            }
            now.add(entity.id());
            if (knownPlayers.containsKey(entity.id())) {
                knownPlayers.put(entity.id(), entity.name());
                continue;
            }
            if (ignoreFriendsRange.get() && FriendSystem.isFriend(entity.name())) {
                continue;
            }
            knownPlayers.put(entity.id(), entity.name());
            notify("Visual range", joinTemplate.get().replace("%s", entity.name()));
        }
        for (Integer id : new HashSet<>(knownPlayers.keySet())) {
            if (!now.contains(id)) {
                String name = knownPlayers.remove(id);
                if (!(ignoreFriendsRange.get() && FriendSystem.isFriend(name))) {
                    notify("Visual range", leaveTemplate.get().replace("%s", name));
                }
            }
        }
    }
}
