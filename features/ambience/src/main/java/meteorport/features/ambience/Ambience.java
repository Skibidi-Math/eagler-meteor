package meteorport.features.ambience;

import incari.framework.game.Weather;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;

/**
 * Ambience: the sky on your client, held to what you choose.
 *
 * <p>Meteor recolors the sky, clouds, lightning and the world's tints through render mixins that
 * intercept the game's color lookups. The port's facade holds two pieces of that surface:
 * {@code overrideSky} (weather and time of day, on this client only, restored when the module
 * turns off) and the pack-sky brightness for resource packs that bring their own skies. Both are
 * applied every tick while the module is on, Meteor's "held until changed" style, and cleared on
 * disable so the server's sky comes back.
 *
 * <p>Known gaps against Meteor 1:1: the per-color tints (sky, cloud, grass, water, fog,
 * lightning) need color-override hooks the facade doesn't take yet (Meteor's
 * {@code DimensionEffectsMixin}, {@code LevelRendererMixin} and the biome tint mixins). The
 * dimension-dependent sky colors are folded into the one weather and time choice here; the
 * {@code end-sky} idea maps onto the pack-sky brightness, which shows whatever skies the
 * player's packs draw.
 */
public final class Ambience extends MeteorModule {

    private enum SkyWeather {
        /** Leave the world's weather alone. */
        World("World's"),
        /** Clear skies. */
        Clear("Clear"),
        /** Rain, everywhere. */
        Rain("Rain"),
        /** Thunderstorm. */
        Thunder("Thunder"),
        /** Snow wherever it falls. */
        Snow("Snow");

        private final String label;

        SkyWeather(String label) {
            this.label = label;
        }
    }

    private final ChoiceSetting<SkyWeather> weather = settings()
            .choice("weather", "Weather", SkyWeather.values(), SkyWeather.World, value -> value.label)
            .describedAs("The weather your client shows, whatever the server sends.");
    private final BooleanSetting customTime = settings()
            .bool("custom-time", "Custom time", false)
            .describedAs("Holds the time of day below on your client.");
    private final IntSetting timeOfDay = settings()
            .integer("time-of-day", "Time of day", 0, 23999, 6000)
            .describedAs("6000 is noon, 18000 midnight.")
            .visibleWhen(customTime::get);
    private final IntSetting packSkies = settings()
            .integer("pack-sky-brightness", "Pack sky brightness", 0, 100, 100)
            .describedAs("How strongly resource packs' custom skies draw in the overworld.");

    public Ambience() {
        super(
                "ambience",
                "Ambience",
                "Holds the sky to the weather and time you choose, on your client.",
                MeteorCategory.WORLD);
        tickEveryTick();
    }

    @Override
    protected void onDisable() {
        MeteorGame game = meteor();
        if (game != null) {
            game.overrideSky(null, -1);
            game.showPackSkies(0);
        }
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        Weather weatherNow =
                switch (weather.get()) {
                    case World -> null;
                    case Clear -> Weather.CLEAR;
                    case Rain -> Weather.RAIN;
                    case Thunder -> Weather.THUNDER;
                    case Snow -> Weather.SNOW;
                };
        int time = customTime.get() ? timeOfDay.get() : -1;
        // Holding both at the world's values clears the override (the facade's contract).
        game.overrideSky(weatherNow, time);
        game.showPackSkies(packSkies.get() / 100F);
    }
}
