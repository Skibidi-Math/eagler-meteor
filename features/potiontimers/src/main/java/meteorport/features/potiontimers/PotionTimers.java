package meteorport.features.potiontimers;

import incari.framework.game.EffectView;
import incari.framework.game.PlayerView;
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
 * Potion Timers: lists your status effects with the time left on each.
 *
 * <p>The framework's player view hands out the effects in the game's own HUD order (longest
 * left first); the module rebuilds the lines on its tick (name, level roman numeral, clock),
 * and the element draws them, allocating nothing per frame. Infinite effects show a dash
 * instead of a clock, Meteor's behavior.
 */
public final class PotionTimers extends MeteorModule {

    private static final int MAX_EFFECTS = 9;
    private static final int PAD_X = 4;
    private static final int PAD_Y = 3;

    private final BooleanSetting showAmplifier = settings()
            .bool("show-amplifier", "Amplifier", true)
            .describedAs("Shows the level as a roman numeral beside the name.");

    private final List<String> names = new ArrayList<>(MAX_EFFECTS);
    private final List<String> timers = new ArrayList<>(MAX_EFFECTS);
    private final List<Boolean> harmful = new ArrayList<>(MAX_EFFECTS);

    public PotionTimers() {
        super("potiontimers", "Potion Timers", "Lists your effects with the time left.", MeteorCategory.HUD);
        tickEveryTick();
        hud(new Timers());
    }

    @Override
    protected void onTick() {
        names.clear();
        timers.clear();
        harmful.clear();
        PlayerView player = system().game().player();
        if (player == null) {
            return;
        }
        int count = Math.min(player.effectCount(), MAX_EFFECTS);
        for (int i = 0; i < count; i++) {
            EffectView effect = player.effect(i);
            String name = effect.name();
            if (showAmplifier.get() && effect.amplifier() > 0) {
                name = name + " " + roman(effect.amplifier() + 1);
            }
            names.add(name);
            timers.add(effect.isInfinite() ? "-" : clock(effect.duration()));
            harmful.add(effect.category() == incari.framework.game.EffectCategory.HARMFUL);
        }
    }

    private static String roman(int value) {
        return switch (value) {
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            case 6 -> "VI";
            default -> "I";
        };
    }

    private static String clock(int ticks) {
        int seconds = (int) Math.ceil(ticks / 20.0);
        return seconds / 60 + ":" + String.format("%02d", seconds % 60);
    }

    private final class Timers extends HudElement {

        private Timers() {
            super("timers", "Potion timers", Anchor.TOP_RIGHT, 4, 4);
        }

        private List<String> shownNames(HudCanvas canvas) {
            if (canvas.editing() && names.isEmpty()) {
                return new ArrayList<>(List.of("Speed II", "Fire Resistance"));
            }
            return names;
        }

        private List<String> shownTimers(HudCanvas canvas) {
            if (canvas.editing() && timers.isEmpty()) {
                return new ArrayList<>(List.of("1:30", "8:00"));
            }
            return timers;
        }

        @Override
        public boolean isVisible() {
            return !names.isEmpty();
        }

        @Override
        public int width(HudCanvas canvas) {
            int width = 0;
            List<String> shownNames = shownNames(canvas);
            List<String> shownTimers = shownTimers(canvas);
            for (int i = 0; i < shownNames.size(); i++) {
                width = Math.max(width, canvas.textWidth(shownNames.get(i)) + canvas.textWidth(shownTimers.get(i)) + 4);
            }
            return width == 0 ? 0 : width + PAD_X * 2;
        }

        @Override
        public int height(HudCanvas canvas) {
            int rows = shownNames(canvas).size();
            return rows == 0 ? 0 : rows * canvas.lineHeight() + PAD_Y * 2 - 1;
        }

        @Override
        public void draw(HudCanvas canvas) {
            List<String> shownNames = shownNames(canvas);
            if (shownNames.isEmpty()) {
                return;
            }
            List<String> shownTimers = shownTimers(canvas);
            canvas.fill(0, 0, width(canvas), height(canvas), Tone.BACKGROUND);
            int y = PAD_Y;
            for (int i = 0; i < shownNames.size(); i++) {
                canvas.text(shownNames.get(i), PAD_X, y, Tone.TEXT);
                int timerX = width(canvas) - PAD_X - canvas.textWidth(shownTimers.get(i));
                Tone tone = i < harmful.size() && harmful.get(i) ? Tone.NEGATIVE : Tone.MUTED;
                canvas.text(shownTimers.get(i), timerX, y, tone);
                y += canvas.lineHeight();
            }
        }
    }
}
