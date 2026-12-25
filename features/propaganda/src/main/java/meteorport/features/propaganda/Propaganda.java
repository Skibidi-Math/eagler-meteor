package meteorport.features.propaganda;

import incari.framework.event.Events;
import incari.framework.hud.WorldOverlay;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Propaganda: no comment, DupersUnited's Propaganda &mdash; the joke module.
 *
 * <p>Every 30 seconds an ad appears somewhere on screen, sized to about a fifth of the screen's
 * shorter side, in one of the mod's four: the dupes Discord, the fake Four Loko, Glitcha and
 * Crosby's sponsors page. The mod blits the mod's own textures; the port has no mod texture pack,
 * so each ad draws as its name on its own colored plate &mdash; same placement rules, same spawn
 * pace. The mod's "click opens the link, right-click removes it" needs a cursor the HUD canvas
 * doesn't hand out yet, so an ad removes itself after its quarter minute instead.
 */
public final class Propaganda extends MeteorModule {

    /** One ad: what it says, and the color its plate draws in. */
    static final String[] ADS = {
        "discord.gg/dupes", "instagram.com/fakefourloko", "glitcha.wtf", "github.com/sponsors/crosby-moe"
    };

    static final int[] PLATE_COLORS = {0xE055FFFF, 0xE0FAB387, 0xE0CBA6F7, 0xE0A6E3A1};

    /** Ticks one ad lives when nothing removes it (the mod's right-click, minus the mouse). */
    static final int AD_LIFETIME_TICKS = 20 * 15;

    /** Ticks between spawns, the mod's 30_000 ms. */
    static final int SPAWN_INTERVAL_TICKS = 20 * 30;

    /** How much of the screen's smaller side one ad covers, the mod's 0.2F. */
    static final float COVERAGE = 0.2f;

    private final List<Ad> active = new ArrayList<>();
    private int sinceSpawn = SPAWN_INTERVAL_TICKS;

    public Propaganda() {
        super("propaganda", "Propaganda", "no comment", MeteorCategory.MISC);
        tickEveryTick();
        on(Events.OVERLAY, this::onOverlay);
    }

    @Override
    protected void onDisable() {
        active.clear();
        sinceSpawn = SPAWN_INTERVAL_TICKS;
    }

    @Override
    protected void onTick() {
        // Starts at the interval so the first ad shows on the first tick: the mod's
        // lastSpawnTime is 0, so its first spawn is immediate.
        if (++sinceSpawn >= SPAWN_INTERVAL_TICKS) {
            sinceSpawn = 0;
            spawn();
        }
        active.removeIf(ad -> --ad.ticksLeft <= 0);
    }

    /** One more ad, at a random place, sized like the mod's 20% coverage rule. */
    void spawn() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        active.add(new Ad(
                random.nextInt(ADS.length), random.nextInt(Math.max(1, 4096)), random.nextInt(Math.max(1, 4096))));
    }

    private void onOverlay(WorldOverlay overlay) {
        if (active.isEmpty()) {
            return;
        }
        int width = overlay.screenWidth();
        int height = overlay.screenHeight();
        int lineHeight = overlay.lineHeight();
        for (Ad ad : active) {
            int w = (int) (COVERAGE * Math.min(width, height));
            int h = lineHeight * 2 + 8;
            int x = Math.floorMod(ad.x, Math.max(1, width - w));
            int y = Math.floorMod(ad.y, Math.max(1, height - h));
            overlay.fill(x, y, w, h, PLATE_COLORS[ad.index]);
            String text = ADS[ad.index];
            int textWidth = overlay.textWidth(text);
            overlay.text(text, x + Math.max(0, (w - textWidth) / 2), y + (h - lineHeight) / 2, 0xFFFFFFFF);
        }
    }

    /** One placed ad: its text index, a pseudo-random place, and the ticks it has left. */
    private static final class Ad {
        final int index;
        final int x;
        final int y;
        int ticksLeft = AD_LIFETIME_TICKS;

        Ad(int index, int x, int y) {
            this.index = index;
            this.x = x;
            this.y = y;
        }
    }

    /** How many ads are up right now (the test's window). */
    int count() {
        return active.size();
    }
}
