package meteorport.features.breadcrumbs;

import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.ColorSetting;
import incari.framework.setting.FloatSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.RenderUtils;

/**
 * Breadcrumbs: draws the line of where you have walked, Meteor's Breadcrumbs.
 *
 * <p>A ring buffer of points is filled on the tick: whenever the player moves at least
 * {@code section-length} blocks from the last point, it's written into the next slot, oldest
 * out when {@code max-sections} is reached. The world listener walks the ring once a frame and
 * joins the points into line segments through the canvas. Changing dimension or leaving the
 * world clears the line, as Meteor clears on a dimension change.
 *
 * <p>Known gaps against Meteor 1:1: none beyond the adapter taking {@code WorldCanvas.line};
 * the segments draw as straight lines between section ends, exactly as Meteor's line mesh does.
 */
public final class Breadcrumbs extends MeteorModule {

    private static final int MAX_SECTIONS = 5000;

    /** The ring of points, three doubles a point, oldest first while {@code count} fills. */
    private final double[] points = new double[MAX_SECTIONS * 3];

    private int head;
    private int count;
    private String lastDimension = "";

    private final IntSetting maxSections = settings()
            .integer("max-sections", "Max sections", 1, MAX_SECTIONS, 1000)
            .describedAs("How many sections of the trail are kept.");
    private final FloatSetting sectionLength = settings()
            .decimal("section-length", "Section length", 0, 1, 0.1f, 0.5f)
            .describedAs("How far you move before the next point is taken.");
    private final ColorSetting color = settings().add(new ColorSetting("color", "Color", 0xE11919, true));

    public Breadcrumbs() {
        super("breadcrumbs", "Breadcrumbs", "Displays a trail behind where you have walked.", MeteorCategory.RENDER);
        tickEveryTick();
        on(Events.WORLD, this::onWorld);
    }

    @Override
    protected void onEnable() {
        count = 0;
        head = 0;
        lastDimension = "";
    }

    @Override
    protected void onDisable() {
        count = 0;
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || world == null) {
            return;
        }
        if (!lastDimension.isEmpty() && !lastDimension.equals(world.dimension())) {
            count = 0;
            head = 0;
        }
        lastDimension = world.dimension();

        double x = self.x();
        double y = self.y();
        double z = self.z();
        if (count > 0 && !farEnough(x, y, z)) {
            return;
        }
        points[head * 3] = x;
        points[head * 3 + 1] = y;
        points[head * 3 + 2] = z;
        head = (head + 1) % capacity();
        if (count < capacity()) {
            count++;
        }
    }

    /** The sections the setting asks for, within the buffer's size. */
    private int capacity() {
        return Math.min(maxSections.get(), MAX_SECTIONS);
    }

    private boolean farEnough(double x, double y, double z) {
        int last = (head - 1 + capacity()) % capacity();
        return Math.abs(x - points[last * 3]) >= sectionLength.get()
                || Math.abs(y - points[last * 3 + 1]) >= sectionLength.get()
                || Math.abs(z - points[last * 3 + 2]) >= sectionLength.get();
    }

    private void onWorld(WorldCanvas canvas) {
        MeteorGame game = meteor();
        if (game == null || game.self() == null || count < 2) {
            return;
        }
        int argb = color.get();
        int cap = capacity();
        int start = (head - count + cap) % cap;
        double px = points[start * 3];
        double py = points[start * 3 + 1];
        double pz = points[start * 3 + 2];
        for (int i = 1; i < count; i++) {
            int at = (start + i) % cap;
            double x = points[at * 3];
            double y = points[at * 3 + 1];
            double z = points[at * 3 + 2];
            RenderUtils.line(canvas, px, py, pz, x, y, z, argb);
            px = x;
            py = y;
            pz = z;
        }
    }
}
