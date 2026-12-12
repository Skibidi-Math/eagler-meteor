package meteorport.features.playerradar;

import incari.framework.hud.Anchor;
import incari.framework.hud.HudCanvas;
import incari.framework.hud.HudElement;
import incari.framework.hud.Tone;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import java.util.ArrayList;
import java.util.List;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.util.FriendSystem;

/**
 * Player Radar: lists the players in your visual range, nearest first.
 *
 * <p>Meteor's radar element sorts by distance and marks friends; the port rebuilds the lines
 * on the module's tick (name, optional distance, an F for friends) into a bounded buffer, and
 * the draw path only reads them, so nothing allocates per frame. The limit and the distance
 * toggle match Meteor's settings; the alignment/border/shadow set collapses into the theme.
 */
public final class PlayerRadar extends MeteorModule {

    private static final int MAX_LINES = 20;
    private static final int PAD_X = 4;
    private static final int PAD_Y = 3;

    private final IntSetting limit = settings().integer("limit", "Limit", 1, MAX_LINES, 10)
            .describedAs("How many players to show.");
    private final IntSetting range = settings().integer("range", "Range", 8, 256, 128)
            .describedAs("How far away a player still counts.");
    private final BooleanSetting distance = settings().bool("distance", "Distance", true)
            .describedAs("Shows the distance beside each name.");

    private final List<String> names = new ArrayList<>(MAX_LINES);
    private final List<String> extras = new ArrayList<>(MAX_LINES);
    private final List<Boolean> friendFlags = new ArrayList<>(MAX_LINES);

    public PlayerRadar() {
        super("playerradar", "Player Radar", "Lists the players in your visual range.", MeteorCategory.HUD);
        tickEveryTick();
        hud(new Radar());
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            names.clear();
            extras.clear();
            friendFlags.clear();
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead()) {
            names.clear();
            extras.clear();
            friendFlags.clear();
            return;
        }

        List<EntityView> players = new ArrayList<>();
        for (EntityView entity : game.entities()) {
            if (entity.isPlayer() && !entity.dead()
                    && entity.distanceTo(self.x(), self.y(), self.z()) <= range.get()) {
                players.add(entity);
            }
        }
        players.sort((a, b) -> Double.compare(
                a.distanceTo(self.x(), self.y(), self.z()),
                b.distanceTo(self.x(), self.y(), self.z())));

        names.clear();
        extras.clear();
        friendFlags.clear();
        int count = Math.min(players.size(), limit.get());
        for (int i = 0; i < count; i++) {
            EntityView player = players.get(i);
            names.add(player.name());
            extras.add(distance.get() ? " " + Math.round(player.distanceTo(self.x(), self.y(), self.z())) + "m" : "");
            friendFlags.add(FriendSystem.isFriend(player.name()));
        }
    }

    private final class Radar extends HudElement {

        private Radar() {
            super("radar", "Player radar", Anchor.TOP_RIGHT, 4, 4);
        }

        private List<String> shownNames(HudCanvas canvas) {
            if (canvas.editing() && names.isEmpty()) {
                return List.of("Steve", "Alex");
            }
            return names;
        }

        private List<String> shownExtras(HudCanvas canvas) {
            if (canvas.editing() && extras.isEmpty()) {
                return List.of(" 32m", " 8m");
            }
            return extras;
        }

        @Override
        public int width(HudCanvas canvas) {
            int width = 0;
            List<String> shownNames = shownNames(canvas);
            List<String> shownExtras = shownExtras(canvas);
            for (int i = 0; i < shownNames.size(); i++) {
                width = Math.max(width, canvas.textWidth(shownNames.get(i)) + canvas.textWidth(shownExtras.get(i)));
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
            List<String> shownExtras = shownExtras(canvas);
            canvas.fill(0, 0, width(canvas), height(canvas), Tone.BACKGROUND);
            int y = PAD_Y;
            for (int i = 0; i < shownNames.size(); i++) {
                int x = PAD_X;
                Tone nameTone = i < friendFlags.size() && friendFlags.get(i) ? Tone.POSITIVE : Tone.TEXT;
                canvas.text(shownNames.get(i), x, y, nameTone);
                x += canvas.textWidth(shownNames.get(i));
                String extra = shownExtras.get(i);
                if (!extra.isEmpty()) {
                    canvas.text(extra, x, y, Tone.MUTED);
                }
                y += canvas.lineHeight();
            }
        }
    }
}
