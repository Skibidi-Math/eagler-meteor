package meteorport.features.messageaura;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.StringSetting;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.util.FriendSystem;

/**
 * Message Aura: sends a message to every player that enters render distance.
 *
 * <p>Meteor fires on the entity-added event; the port has no per-entity event, so each tick the
 * module diffs the known player ids against the entities the client holds (the game's own list
 * already excludes the local player), and greets the arrivals through {@code game.sendChat("/msg
 * <name> <message>")}. The seen set is cleared when the module turns off, so rejoining
 * re-greets.
 *
 * <p>Known gaps against Meteor 1:1: the greeting lands on the next tick after arrival rather
 * than the arrival instant, and the ignore-friends toggle reads the port's friend system.
 */
public final class MessageAura extends MeteorModule {

    private final StringSetting message = settings()
            .add(new StringSetting("message", "Message", "Meteor on Crack!"))
            .describedAs(
                    "Sent to each player that enters render distance; text settings don't render in the settings screen yet.");
    private final BooleanSetting ignoreFriends = settings()
            .bool("ignore-friends", "Ignore friends", false)
            .describedAs("Skips players on the friends list.");

    private final Set<Integer> seen = new HashSet<>();

    public MessageAura() {
        super("messageaura", "Message Aura", "Messages every player that enters render distance.", MeteorCategory.MISC);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        seen.clear();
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

        List<EntityView> entities = game.entities();
        Set<Integer> now = new HashSet<>();
        for (EntityView entity : entities) {
            if (!entity.isPlayer() || entity.dead()) {
                continue;
            }
            now.add(entity.id());
            if (seen.contains(entity.id())) {
                continue;
            }
            seen.add(entity.id());
            if (entity.name().isEmpty()) {
                continue;
            }
            if (ignoreFriends.get() && FriendSystem.isFriend(entity.name())) {
                continue;
            }
            game.sendChat("/msg " + entity.name() + " " + message.get());
        }

        // Remember this tick's players; arrivals are the diff, departures just leave the set.
        seen.retainAll(now);
    }
}
