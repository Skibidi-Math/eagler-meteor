package meteorport.features.enabledmodules;

import incari.framework.Category;
import incari.framework.Module;
import incari.framework.ModuleSystem;
import incari.framework.hud.Anchor;
import incari.framework.hud.HudCanvas;
import incari.framework.hud.HudElement;
import incari.framework.setting.BooleanSetting;
import java.util.ArrayList;
import java.util.List;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * HUD: displays your enabled modules, DupersUnited's HUD.
 *
 * <p>The mod draws one line per enabled module of its families, grouped by three toggles:
 * Render, Misc and Glitcha. The port's module families stand in: Render lists the port's Visual
 * modules, Misc the port's Utility-and-Misc ones, and Glitcha &mdash; the mods' own packet family
 * &mdash; the port's Packet ones, plus the HUD elements themselves. One line each, in the menu's
 * order.
 */
public final class EnabledModules extends MeteorModule {

    private final BooleanSetting render = settings()
            .bool("render", "Render", true)
            .describedAs("Lists the enabled Visual modules.");
    private final BooleanSetting misc = settings()
            .bool("misc", "Misc", true)
            .describedAs("Lists the enabled Utility modules.");
    private final BooleanSetting glitcha = settings()
            .bool("glitcha", "Glitcha", true)
            .describedAs("Lists the enabled Packet modules and HUD elements, the mods' own family.");

    public EnabledModules() {
        super("enabled-modules", "HUD", "Displays your enabled modules.", MeteorCategory.HUD);
        tickEveryTick();
        hud(new Line());
    }

    /** The lines the HUD draws, rebuilt on the tick, so the draw never allocates. */
    private final List<String> cached = new ArrayList<>();

    @Override
    protected void onTick() {
        cached.clear();
        cached.addAll(lines(system()));
    }

    /** The lines the HUD draws: one per enabled module in the toggled families. */
    List<String> lines(ModuleSystem system) {
        List<String> lines = new ArrayList<>();
        if (system == null) {
            return lines;
        }
        for (Module module : system.modules()) {
            if (!module.isEnabled() || module.isAlwaysOn()) {
                continue;
            }
            Category category = module.category();
            boolean wanted = (render.get() && category == Category.VISUAL)
                    || (misc.get() && category == Category.UTILITY)
                    || (glitcha.get()
                            && (category == Category.PACKET || category == Category.HUD));
            if (wanted) {
                lines.add(module.name());
            }
        }
        return lines;
    }

    private final class Line extends HudElement {

        private Line() {
            super("enabled-modules", "HUD", Anchor.TOP_RIGHT, 2, 2);
        }

        @Override
        public int width(HudCanvas canvas) {
            int width = 0;
            for (String line : cached) {
                width = Math.max(width, canvas.textWidth(line));
            }
            return width;
        }

        @Override
        public int height(HudCanvas canvas) {
            return cached.size() * canvas.lineHeight();
        }

        @Override
        public void draw(HudCanvas canvas) {
            int y = 0;
            for (String line : cached) {
                canvas.text(line, 0, y, 0xFFFFFFFF);
                y += canvas.lineHeight();
            }
        }
    }
}
