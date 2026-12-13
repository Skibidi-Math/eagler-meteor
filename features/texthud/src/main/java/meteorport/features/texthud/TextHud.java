package meteorport.features.texthud;

import incari.framework.hud.Anchor;
import incari.framework.hud.HudCanvas;
import incari.framework.hud.TextElement;
import incari.framework.setting.IntSetting;
import incari.framework.setting.StringSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import org.jspecify.annotations.Nullable;

/**
 * Text HUD: one line of text with live values dropped in.
 *
 * <p>Meteor's element runs Starscript; the port takes a template with the built-in variables
 * the facade can answer: {@code %fps}, {@code %health}, {@code %food}, {@code %pos}, plus the
 * literal text around them. The line is rebuilt only when a substituted value or the template
 * changes, so the draw path hands back a cached string; the update delay paces the refresh
 * like Meteor's.
 *
 * <p>Settings screen note: the template is a text setting, edited through the profile config
 * until the settings screen renders text rows; the README lists the variables.
 */
public final class TextHud extends MeteorModule {

    private final StringSetting template = settings()
            .add(new StringSetting("text", "Text", "FPS: %fps | Health: %health"))
            .describedAs(
                    "Variables: %fps %health %food %pos; edit through the profile config until text settings render.");
    private final IntSetting updateDelay = settings()
            .integer("update-delay", "Update delay (ticks)", 0, 20, 0)
            .describedAs("Ticks between value refreshes; 0 refreshes every tick.");

    private String cachedTemplate = "";
    private String built = "";
    private int lastFps = -1;
    private int lastHealth = -1;
    private int lastFood = -1;
    private int lastPosX = Integer.MIN_VALUE;
    private int lastPosY;
    private int lastPosZ;
    private int countdown;

    public TextHud() {
        super("texthud", "Text HUD", "One line of text with live values dropped in.", MeteorCategory.HUD);
        tickEveryTick();
        hud(new Line());
    }

    @Override
    protected void onTick() {
        if (updateDelay.get() > 0 && ++countdown < updateDelay.get()) {
            return;
        }
        countdown = 0;
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        int fps = game.fps();
        int health = self == null ? -1 : Math.round(self.health() + self.absorption());
        int food = self == null ? -1 : self.food();
        int posX = self == null ? Integer.MIN_VALUE : (int) Math.floor(self.x());
        int posY = self == null ? 0 : (int) Math.floor(self.y());
        int posZ = self == null ? 0 : (int) Math.floor(self.z());

        String nextTemplate = template.get();
        if (nextTemplate.equals(cachedTemplate)
                && fps == lastFps
                && health == lastHealth
                && food == lastFood
                && posX == lastPosX
                && posY == lastPosY
                && posZ == lastPosZ) {
            return;
        }
        cachedTemplate = nextTemplate;
        lastFps = fps;
        lastHealth = health;
        lastFood = food;
        lastPosX = posX;
        lastPosY = posY;
        lastPosZ = posZ;
        built = nextTemplate
                .replace("%fps", Integer.toString(fps))
                .replace("%health", health < 0 ? "-" : Integer.toString(health))
                .replace("%food", food < 0 ? "-" : Integer.toString(food))
                .replace("%pos", posX == Integer.MIN_VALUE ? "-" : posX + ", " + posY + ", " + posZ);
    }

    private final class Line extends TextElement {

        private Line() {
            super("text", "Text HUD", Anchor.TOP_LEFT, 2, 2);
        }

        @Override
        protected @Nullable String text(HudCanvas canvas) {
            if (canvas.editing() && built.isEmpty()) {
                return "FPS: 60 | Health: 20";
            }
            return built.isEmpty() ? null : built;
        }
    }
}
