package meteorport.features.marker;

import incari.framework.event.Events;
import incari.framework.hud.Shape;
import incari.framework.hud.WorldCanvas;
import incari.framework.lang.Lang;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ColorSetting;
import incari.framework.setting.Key;
import incari.framework.setting.KeySetting;
import incari.framework.waypoint.Waypoint;
import incari.framework.waypoint.Waypoints;
import java.util.List;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.RenderUtils;
import org.jspecify.annotations.Nullable;

/**
 * Marker: renders shapes for large scale projects, Meteor's Marker.
 *
 * <p>The {@code add} key marks the block you stand in and the {@code remove} key takes the
 * nearest mark back. Each mark is a waypoint of the framework's per-world store under a {@code
 * Marker N} name, so it persists with the world's waypoints (on a server, for the visit, as the
 * deaths' do) and is editable in the waypoint editor. The marks are drawn as boxes through walls,
 * each with an optional beam and tracer lines, in the color the mark was made with.
 *
 * <p>Known gaps against Meteor 1:1: Meteor's markers are named shapes - a cuboid between two
 * corners, a sphere around a centre - each with a config of its own and a marker editor screen;
 * the port marks single blocks, because a position-pair setting doesn't exist in the framework
 * yet, and the per-marker fields are the framework waypoint's own, edited in the waypoint
 * editor.
 */
public final class Marker extends MeteorModule {

    /** The names the module's marks carry, and the prefix it recognises them by. */
    static final String NAME_PREFIX = "Marker ";

    /** A server's world ({@code Game.world()}) starts with this: one address, many maps. */
    private static final String SERVER_PREFIX = "server/";

    /** How far away a mark the remove key may take, in blocks. */
    private static final double REMOVE_RANGE = 64;

    @SuppressWarnings("UnusedVariable")
    // The keys act through their onPress handlers; the fields keep the settings reachable.
    private final KeySetting addKey = settings()
            .key("add", "Add marker key", Key.NONE)
            .describedAs("Marks the block you stand in.")
            .onPress(this::addMarker);

    @SuppressWarnings("UnusedVariable")
    private final KeySetting removeKey = settings()
            .key("remove", "Remove marker key", Key.NONE)
            .describedAs("Takes the nearest mark back.")
            .onPress(this::removeNearest);

    private final BooleanSetting box = settings().bool("box", "Box", true).describedAs("Draws a box around each mark.");
    private final BooleanSetting beam =
            settings().bool("beam", "Beam", true).describedAs("Draws a beacon beam up from each mark.");
    private final BooleanSetting tracers =
            settings().bool("tracers", "Tracers", false).describedAs("Draws a line to each mark.");
    private final ColorSetting color =
            settings().add(new ColorSetting("color", "Color", 0x00C8FF, true)).describedAs("The color new marks take.");

    public Marker() {
        super("marker", "Marker", "Renders shapes. Useful for large scale projects.", MeteorCategory.RENDER);
        on(Events.WORLD, this::onWorld);
    }

    private void addMarker() {
        MeteorGame game = meteor();
        Waypoints store = store();
        if (game == null || game.self() == null || store == null || game.worldView() == null) {
            return;
        }
        SelfView self = game.self();
        Waypoint marker = new Waypoint(
                nextName(store.all()),
                (int) Math.floor(self.x()),
                (int) Math.floor(self.y()),
                (int) Math.floor(self.z()),
                game.worldView().dimension(),
                color.get(),
                Shape.SQUARE);
        // The module draws its own beams; the waypoint's stays off so both aren't drawn.
        marker.setBeam(false);
        marker.setTemporary(onServer(store.world()));
        store.add(marker);
        info(Lang.format("%s placed.", marker.name()));
    }

    private void removeNearest() {
        MeteorGame game = meteor();
        Waypoints store = store();
        if (game == null || game.self() == null || store == null) {
            return;
        }
        SelfView self = game.self();
        Waypoint nearest = null;
        double best = REMOVE_RANGE;
        for (Waypoint waypoint : store.all()) {
            if (!isMarker(waypoint)) {
                continue;
            }
            double distance = Math.sqrt(waypoint.distanceSquared(self.x(), self.y(), self.z()));
            if (distance < best) {
                best = distance;
                nearest = waypoint;
            }
        }
        if (nearest == null) {
            info(Lang.tr("No marker in range."));
            return;
        }
        store.remove(nearest);
        info(Lang.format("%s removed.", nearest.name()));
    }

    /** Whether a waypoint is one of the module's marks, by its name prefix. */
    private static boolean isMarker(Waypoint waypoint) {
        return waypoint.name().startsWith(NAME_PREFIX);
    }

    /** "Marker 1" in the player's language, or the first number after it no mark is called. */
    private static String nextName(List<Waypoint> waypoints) {
        for (int n = waypoints.size() + 1; ; n++) {
            String name = Lang.format("Marker %s", n);
            boolean taken = false;
            for (Waypoint waypoint : waypoints) {
                if (waypoint.name().equals(name)) {
                    taken = true;
                    break;
                }
            }
            if (!taken) {
                return name;
            }
        }
    }

    /** Whether the world is a server's: there the marks last for the visit only. */
    private static boolean onServer(String world) {
        return world.startsWith(SERVER_PREFIX);
    }

    private void onWorld(WorldCanvas canvas) {
        MeteorGame game = meteor();
        Waypoints store = store();
        if (game == null || game.self() == null || store == null || game.worldView() == null) {
            return;
        }
        WorldView world = game.worldView();
        String dimension = world.dimension();
        int argb = RenderUtils.withAlpha(color.get(), 255);
        double cameraX = canvas.cameraX();
        double cameraY = canvas.cameraY();
        double cameraZ = canvas.cameraZ();
        for (Waypoint marker : store.all()) {
            // A plain read over the store's view: nothing is made for the frame.
            if (!isMarker(marker) || !marker.isVisible() || !marker.dimension().equals(dimension)) {
                continue;
            }
            if (box.get()) {
                RenderUtils.box(
                        canvas,
                        marker.x(),
                        marker.y(),
                        marker.z(),
                        marker.x() + 1,
                        marker.y() + 1,
                        marker.z() + 1,
                        RenderUtils.withAlpha(marker.rgb(), 255),
                        RenderUtils.withAlpha(marker.rgb(), 50));
            }
            if (beam.get()) {
                canvas.beam(marker.x(), marker.y(), marker.z(), marker.rgb());
            }
            if (tracers.get()) {
                RenderUtils.line(
                        canvas, cameraX, cameraY, cameraZ, marker.x() + 0.5, marker.y() + 0.5, marker.z() + 0.5, argb);
            }
        }
    }

    /** The framework's waypoint store, or null outside a world. */
    private @Nullable Waypoints store() {
        Waypoints waypoints = system().waypoints();
        return waypoints.world() == null ? null : waypoints;
    }
}
