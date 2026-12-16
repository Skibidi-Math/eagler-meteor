package meteorport.features.activemodules;

import incari.framework.Module;
import incari.framework.ModuleSystem;
import incari.framework.hud.Anchor;
import incari.framework.hud.HudCanvas;
import incari.framework.hud.HudElement;
import incari.framework.hud.Tone;
import incari.framework.setting.BooleanSetting;
import java.util.ArrayList;
import java.util.List;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Active Modules: lists the modules you have on, Meteor's HUD staple.
 *
 * <p>The list is rebuilt on the module's tick and only when the module system's revision has
 * moved (a toggle or a profile load), so the draw path reads finished strings and allocates
 * nothing per frame. The background, a sort order (menu order or alphabetical) and the accent
 * tone for the names match Meteor's look through the port's theme tones.
 */
public final class ActiveModules extends MeteorModule {

    private static final int MAX_LINES = 32;
    private static final int PAD_X = 4;
    private static final int PAD_Y = 3;

    private final BooleanSetting alphabetical = settings()
            .bool("alphabetical", "Alphabetical", false)
            .describedAs("Sorts the names alphabetically instead of menu order.");
    private final BooleanSetting biggest =
            settings().bool("biggest", "Biggest", true).describedAs("Sorts longest name first, Meteor's default.");
    private final BooleanSetting background = settings().bool("background", "Background", true);

    private final List<String> names = new ArrayList<>(MAX_LINES);
    private long lastRevision = -1;
    private boolean lastAlphabetical;
    private boolean lastBiggest;

    public ActiveModules() {
        super("activemodules", "Active Modules", "Lists the modules you have on.", MeteorCategory.HUD);
        tickEveryTick();
        hud(new ListElement());
    }

    @Override
    protected void onTick() {
        ModuleSystem system = system();
        long revision = system.revision();
        boolean alphabeticalNow = alphabetical.get();
        boolean biggestNow = !alphabeticalNow && biggest.get();
        if (revision == lastRevision && alphabeticalNow == lastAlphabetical && biggestNow == lastBiggest) {
            return;
        }
        lastRevision = revision;
        lastAlphabetical = alphabeticalNow;
        lastBiggest = biggestNow;
        names.clear();
        for (Module module : system.modules()) {
            if (module.isEnabled() && !module.isAlwaysOn()) {
                names.add(module.name());
            }
        }
        if (alphabeticalNow) {
            names.sort(String.CASE_INSENSITIVE_ORDER);
        } else if (biggest.get()) {
            // Meteor's Biggest sort: the widest rows draw nearest the anchor.
            names.sort((a, b) -> Integer.compare(b.length(), a.length()));
        }
    }

    private final class ListElement extends HudElement {

        private ListElement() {
            super("list", "Active modules", Anchor.TOP_RIGHT, 4, 4);
        }

        private int padX() {
            return background.get() ? PAD_X : 0;
        }

        private int padY() {
            return background.get() ? PAD_Y : 0;
        }

        private List<String> lines(HudCanvas canvas) {
            if (canvas.editing() && names.isEmpty()) {
                return new ArrayList<>(List.of("Kill Aura", "Flight"));
            }
            return names;
        }

        @Override
        public int width(HudCanvas canvas) {
            int width = 0;
            for (String line : lines(canvas)) {
                width = Math.max(width, canvas.textWidth(line));
            }
            return width == 0 ? 0 : width + padX() * 2;
        }

        @Override
        public int height(HudCanvas canvas) {
            int rows = lines(canvas).size();
            return rows == 0 ? 0 : rows * canvas.lineHeight() + padY() * 2 - 1;
        }

        @Override
        public void draw(HudCanvas canvas) {
            List<String> lines = lines(canvas);
            if (lines.isEmpty()) {
                return;
            }
            if (background.get()) {
                canvas.fill(0, 0, width(canvas), height(canvas), Tone.BACKGROUND);
            }
            int y = padY();
            for (String line : lines) {
                canvas.text(line, padX(), y, Tone.ACCENT);
                y += canvas.lineHeight();
            }
        }
    }
}
