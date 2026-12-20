package meteorport.features.compasshud;

import incari.framework.game.PlayerView;
import incari.framework.hud.Anchor;
import incari.framework.hud.HudCanvas;
import incari.framework.hud.HudElement;
import incari.framework.hud.Tone;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;
import meteorport.util.Rotations;

/**
 * Compass HUD: a horizontal compass strip that follows your heading.
 *
 * <p>The eight compass points are laid across the strip by their bearing against your heading
 * (the framework player view's heading, degrees clockwise from north); the point nearest the
 * center is the one you face, north is drawn in the theme's bad-news tone like Meteor's red
 * north, and a small marker sits at dead center. The strip is fixed size, the labels are
 * constants, and the draw path allocates nothing.
 */
public final class CompassHUD extends MeteorModule {

    private static final String[] LABELS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
    private static final int[] BEARINGS = {0, 45, 90, 135, 180, 225, 270, 315};
    private static final int SPREAD = 60;
    private static final int WIDTH = 240;
    private static final int HEIGHT_PAD = 4;

    public CompassHUD() {
        super("compasshud", "Compass HUD", "A compass strip following your heading.", MeteorCategory.HUD);
        hud(new Strip());
    }

    private final class Strip extends HudElement {

        private Strip() {
            super("compass", "Compass", Anchor.TOP, 0, 2);
        }

        private float heading(HudCanvas canvas) {
            if (canvas.editing()) {
                return 0;
            }
            PlayerView player = system().game().player();
            return player == null ? 0 : player.heading();
        }

        @Override
        public int width(HudCanvas canvas) {
            return WIDTH;
        }

        @Override
        public int height(HudCanvas canvas) {
            return canvas.lineHeight() + HEIGHT_PAD;
        }

        @Override
        public void draw(HudCanvas canvas) {
            float heading = heading(canvas);
            int lineHeight = canvas.lineHeight();
            int centerY = lineHeight / 2 + 1;

            // The center marker, Meteor's pointer.
            canvas.fill(WIDTH / 2 - 1, 0, 2, height(canvas), Tone.MUTED);

            for (int i = 0; i < LABELS.length; i++) {
                float delta = Rotations.wrapDegrees(BEARINGS[i] - heading);
                if (delta < -SPREAD || delta > SPREAD) {
                    continue;
                }
                String label = LABELS[i];
                int x = WIDTH / 2 + Math.round(delta * (WIDTH / 2.0f - 8) / SPREAD) - canvas.textWidth(label) / 2;
                Tone tone = BEARINGS[i] == 0 ? Tone.NEGATIVE : Tone.TEXT;
                canvas.text(label, x, centerY - lineHeight / 2, tone);
            }
        }
    }
}
