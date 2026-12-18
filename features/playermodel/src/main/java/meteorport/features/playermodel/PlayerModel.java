package meteorport.features.playermodel;

import incari.framework.hud.Anchor;
import incari.framework.hud.HudCanvas;
import incari.framework.hud.HudElement;
import incari.framework.hud.Tone;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Player Model: shows your character on the HUD, turning with your view.
 *
 * <p>Meteor renders a live 3D player model (its own entity renderer over a fake player, scaled
 * onto the HUD, rotating with the camera). The HUD canvas here is flat: fills, discs and item
 * icons, no 3D model or player texture, so the element draws an honest flat stand-in — a head
 * disc over a body panel sized like the model — that turns nothing with your view.
 *
 * <p>Known gap (PARTIAL): the real element needs the game's player preview on the HUD canvas
 * (Meteor's {@code PlayerModelHud} drives its renderer directly; the port's canvas grows a
 * model draw before this can be more than a placeholder).
 */
public final class PlayerModel extends MeteorModule {

    private static final int SIZE = 60;

    public PlayerModel() {
        super("playermodel", "Player Model", "Shows your character on the HUD.", MeteorCategory.HUD);
        hud(new Figure());
    }

    private static final class Figure extends HudElement {

        private Figure() {
            super("model", "Player model", Anchor.BOTTOM_LEFT, 4, 4);
        }

        @Override
        public int width(HudCanvas canvas) {
            return SIZE;
        }

        @Override
        public int height(HudCanvas canvas) {
            return SIZE;
        }

        @Override
        public void draw(HudCanvas canvas) {
            // The flat stand-in: head disc, body and legs panel, arms as side fills.
            int head = SIZE / 3;
            canvas.disc(SIZE / 2.0f, head / 2.0f + 2, head / 2.0f, Tone.ACCENT);
            int bodyTop = head + 6;
            int bodyHeight = SIZE - bodyTop - 2;
            canvas.fill(SIZE / 2 - 7, bodyTop, 14, bodyHeight, Tone.ACCENT);
            canvas.fill(SIZE / 2 - 11, bodyTop, 3, bodyHeight - 6, Tone.ACCENT);
            canvas.fill(SIZE / 2 + 8, bodyTop, 3, bodyHeight - 6, Tone.ACCENT);
            canvas.fill(SIZE / 2 - 7, bodyTop + bodyHeight, 6, 2, Tone.EDGE);
            canvas.fill(SIZE / 2 + 1, bodyTop + bodyHeight, 6, 2, Tone.EDGE);
        }
    }
}
