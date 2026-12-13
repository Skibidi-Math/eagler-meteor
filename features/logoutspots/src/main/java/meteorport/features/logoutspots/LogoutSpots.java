package meteorport.features.logoutspots;

import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ColorSetting;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.util.RenderUtils;

/**
 * Logout Spots: draws a box where another player logged out, Meteor's LogoutSpots.
 *
 * <p>On the tick the port diffs the players it can see against the ones it saw last tick: a
 * player that goes missing leaves a spot at its last known position, and a player that comes
 * back (or is newly seen at a spot's position) clears the spot, as Meteor removes the entry when
 * the entity is added again. Joining or leaving the world clears everything. Spots draw as boxes, full
 * height or a flat square at the feet, in one color.
 *
 * <p>Known gaps against Meteor 1:1: Meteor keys spots by UUID from the tab list and draws the
 * player's name and health over the box; the facade gives names only through the entities, so
 * the port keys by name and draws no label, and the 2D health tag would need the overlay pass
 * to carry it (the same gap Nametags has). Meteor also drops spots on a dimension change; the
 * port keeps them, since the facade hides dimensions per player.
 */
public final class LogoutSpots extends MeteorModule {

    private static final int MAX_SPOTS = 16;

    /** Where players were last tick, by name. */
    private final java.util.HashMap<String, Seen> seen = new java.util.HashMap<>();

    /** The logout spots, oldest first; {@code 0} count means empty. */
    private final String[] names = new String[MAX_SPOTS];

    private final double[] xs = new double[MAX_SPOTS];
    private final double[] ys = new double[MAX_SPOTS];
    private final double[] zs = new double[MAX_SPOTS];
    private int count;

    private final BooleanSetting fullHeight = settings().bool("full-height", "Full height", true);
    private final FloatSetting range =
            settings().decimal("range", "Range", 0, 256, 1, 128).describedAs("How far away a spot is still drawn.");

    private final ColorSetting fillColor = settings().add(new ColorSetting("fill-color", "Fill", 0xFF00FF, true));
    private final ColorSetting lineColor = settings().add(new ColorSetting("line-color", "Lines", 0xFF00FF, true));

    /** Where a player was last seen. */
    private static final class Seen {
        double x;
        double y;
        double z;
    }

    public LogoutSpots() {
        super("logout-spots", "Logout Spots", "Marks where other players logged out.", MeteorCategory.RENDER);
        tickEveryTick();
        on(Events.WORLD, this::onWorld);
        on(Events.JOIN, server -> clear());
        on(Events.LEAVE, this::onLeave);
    }

    @Override
    protected void onEnable() {
        clear();
    }

    private void onLeave() {
        clear();
    }

    /** Forgets every seen player and spot. */
    private void clear() {
        seen.clear();
        count = 0;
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

        // Players seen this tick.
        java.util.HashSet<String> present = new java.util.HashSet<>();
        for (EntityView entity : game.entities()) {
            if (!entity.isPlayer() || entity.dead() || isSelf(entity, self)) {
                continue;
            }
            String name = entity.name();
            present.add(name);
            Seen spot = seen.get(name);
            if (spot == null) {
                spot = new Seen();
                seen.put(name, spot);
                forget(name);
            }
            spot.x = entity.x();
            spot.y = entity.y();
            spot.z = entity.z();
        }

        // Anyone gone since last tick becomes a spot at their last position.
        for (java.util.Map.Entry<String, Seen> entry : seen.entrySet()) {
            if (!present.contains(entry.getKey())) {
                remember(entry.getKey(), entry.getValue());
            }
        }

        // Spots whose player is back are no longer spots.
        for (int i = count - 1; i >= 0; i--) {
            if (present.contains(names[i])) {
                forget(names[i]);
            }
        }
    }

    /** Records or moves the spot of a player who logged out. */
    private void remember(String name, Seen spot) {
        for (int i = 0; i < count; i++) {
            if (names[i].equals(name)) {
                return;
            }
        }
        if (count == MAX_SPOTS) {
            return;
        }
        names[count] = name;
        xs[count] = spot.x;
        ys[count] = spot.y;
        zs[count] = spot.z;
        count++;
    }

    /** Removes a player's spot. */
    private void forget(String name) {
        for (int i = count - 1; i >= 0; i--) {
            if (names[i].equals(name)) {
                for (int at = i; at < count - 1; at++) {
                    names[at] = names[at + 1];
                    xs[at] = xs[at + 1];
                    ys[at] = ys[at + 1];
                    zs[at] = zs[at + 1];
                }
                names[count - 1] = null;
                count--;
            }
        }
    }

    private void onWorld(WorldCanvas canvas) {
        MeteorGame game = meteor();
        if (game == null || game.self() == null) {
            return;
        }
        double maxRange = range.get();
        double cameraX = canvas.cameraX();
        double cameraY = canvas.cameraY();
        double cameraZ = canvas.cameraZ();
        for (int i = 0; i < count; i++) {
            double dx = xs[i] - cameraX;
            double dy = ys[i] - cameraY;
            double dz = zs[i] - cameraZ;
            if (maxRange > 0 && dx * dx + dy * dy + dz * dz > maxRange * maxRange) {
                continue;
            }
            double half = 0.3;
            double top = fullHeight.get() ? ys[i] + 1.8 : ys[i] + 0.1;
            RenderUtils.box(
                    canvas,
                    xs[i] - half,
                    ys[i],
                    zs[i] - half,
                    xs[i] + half,
                    top,
                    zs[i] + half,
                    lineColor.get(),
                    fillColor.get());
        }
    }

    /** Whether the entity is the local player's own body the client still lists. */
    private static boolean isSelf(EntityView entity, SelfView self) {
        return Math.abs(entity.x() - self.x()) < 0.01
                && Math.abs(entity.y() - self.y()) < 0.01
                && Math.abs(entity.z() - self.z()) < 0.01;
    }
}
