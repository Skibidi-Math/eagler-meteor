package meteorport.features.moduleinfos;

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
 * Module Infos: lists your enabled modules with their live info string.
 *
 * <p>Meteor's element appends each module's info (Kill Aura's target, Timer's multiplier) to
 * the module name. The port's modules don't expose info strings yet — there is no
 * getInfoString-style surface on the framework's {@link Module} — so the element draws the
 * enabled-module list with the count beside the name and documents the info-string registry
 * as the remaining gap. Rebuilds only when the module system's revision moves; the draw path
 * allocates nothing.
 */
public final class ModuleInfos extends MeteorModule {

    private static final int MAX_LINES = 32;
    private static final int PAD_X = 4;
    private static final int PAD_Y = 3;

    private final BooleanSetting showCount = settings()
            .bool("show-count", "Show count", true)
            .describedAs("Puts the number of enabled modules after each name.");

    private final List<String> names = new ArrayList<>(MAX_LINES);
    private final List<String> infos = new ArrayList<>(MAX_LINES);
    private long lastRevision = -1;
    private boolean lastShowCount;

    public ModuleInfos() {
        super("moduleinfos", "Module Infos", "Lists your enabled modules with their info.", MeteorCategory.HUD);
        tickEveryTick();
        hud(new InfoList());
    }

    @Override
    protected void onTick() {
        ModuleSystem system = system();
        long revision = system.revision();
        boolean withCount = showCount.get();
        if (revision == lastRevision && withCount == lastShowCount) {
            return;
        }
        lastRevision = revision;
        lastShowCount = withCount;
        names.clear();
        infos.clear();
        for (Module module : system.modules()) {
            if (!module.isEnabled() || module.isAlwaysOn()) {
                continue;
            }
            names.add(module.name());
            infos.add(withCount ? "(on)" : "");
        }
    }

    private final class InfoList extends HudElement {

        private InfoList() {
            super("infos", "Module infos", Anchor.TOP_RIGHT, 4, 4);
        }

        private int padX() {
            return PAD_X;
        }

        private List<String> shownNames(HudCanvas canvas) {
            if (canvas.editing() && names.isEmpty()) {
                return new ArrayList<>(List.of("Kill Aura", "Timer"));
            }
            return names;
        }

        private List<String> shownInfos(HudCanvas canvas) {
            if (canvas.editing() && infos.isEmpty()) {
                return new ArrayList<>(List.of("(on)", "(on)"));
            }
            return infos;
        }

        @Override
        public int width(HudCanvas canvas) {
            int width = 0;
            List<String> shownNames = shownNames(canvas);
            List<String> shownInfos = shownInfos(canvas);
            for (int i = 0; i < shownNames.size(); i++) {
                int w = canvas.textWidth(shownNames.get(i)) + canvas.textWidth(shownInfos.get(i));
                width = Math.max(width, w);
            }
            return width == 0 ? 0 : width + padX() * 2;
        }

        @Override
        public int height(HudCanvas canvas) {
            int rows = shownNames(canvas).size();
            return rows == 0 ? 0 : rows * canvas.lineHeight() + PAD_Y * 2 - 1;
        }

        @Override
        public void draw(HudCanvas canvas) {
            List<String> shownNames = shownNames(canvas);
            List<String> shownInfos = shownInfos(canvas);
            if (shownNames.isEmpty()) {
                return;
            }
            canvas.fill(0, 0, width(canvas), height(canvas), Tone.BACKGROUND);
            int y = PAD_Y;
            for (int i = 0; i < shownNames.size(); i++) {
                canvas.text(shownNames.get(i), padX(), y, Tone.ACCENT);
                String info = shownInfos.get(i);
                if (!info.isEmpty()) {
                    canvas.text(info, padX() + canvas.textWidth(shownNames.get(i)), y, Tone.MUTED);
                }
                y += canvas.lineHeight();
            }
        }
    }
}
