package meteorport.features.chams;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ColorSetting;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Chams: tweaks how entities render, Meteor's Chams.
 *
 * <p>The settings mirror Meteor's groups: through-walls rendering with a shader color, player
 * model tweaks (texture, color, scale), end-crystal tweaks (scale, bounce, rotation speed), and
 * the hand's color and texture.
 *
 * <p>Known gaps against Meteor 1:1: the rendering. Meteor's chams run in the render pipeline —
 * a depth-ignoring pass that draws the chosen entities through walls in a flat color, model
 * scales on players and crystals, and a recolored hand — all through its entity-renderer and
 * hand-renderer mixins. The facade has no entity render hook: no draw to re-style, no depth test
 * to relax, no model matrix to scale. The one thing the framework does serve is the hurt tint
 * ({@code overrideHitColor}), which this module does not touch since it isn't chams. The
 * settings are kept so profiles stay close to Meteor's and the module is ready for the hook.
 * Hooks: the entity render pass (through walls, model tweaks) and the hand pass (see README).
 */
public final class Chams extends MeteorModule {

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting throughWalls = settings()
            .bool("through-walls", "Through walls", true)
            .describedAs("Draws the chosen entities through walls in the shader color.");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final ColorSetting shaderColor =
            settings().add(new ColorSetting("shader-color", "Color", 0x96FFFFFF, true));

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting ignoreSelf = settings().bool("ignore-self", "Ignore self", true);

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting players = settings().bool("players", "Player model tweaks", false);

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final FloatSetting playersScale = settings().decimal("players-scale", "Player scale", 0, 5, 0.1f, 1);

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting crystals = settings().bool("crystals", "Crystal tweaks", false);

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final FloatSetting crystalsScale = settings().decimal("crystals-scale", "Crystal scale", 0, 5, 0.1f, 0.6f);

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting hand = settings().bool("hand", "Hand tweaks", false);

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final ColorSetting handColor =
            settings().add(new ColorSetting("hand-color", "Hand color", 0x96C687FE, true));

    public Chams() {
        super("chams", "Chams", "Tweaks how entities are drawn, through walls and recolored.", MeteorCategory.RENDER);
    }
}
