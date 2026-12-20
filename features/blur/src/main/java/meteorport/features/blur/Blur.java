package meteorport.features.blur;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Blur: blurs the world behind the screens you open, Meteor's Blur.
 *
 * <p>The settings mirror Meteor's: the blur strength as Meteor counts it (their strength table
 * pairs passes and radii), the fade time as the blur eases in and out, and which screens take it
 * — the client's own, inventories, the chat, and everything else.
 *
 * <p>Known gaps against Meteor 1:1: the blur itself. Meteor takes the frame after the world
 * renders, runs its own blur pipeline over it and draws it behind the open screen; the facade
 * has no post-process hook for screens — no frame to read, no shader to run, and the
 * framework's motion blur is a different effect over the world, not a backdrop for screens. The
 * settings are kept so profiles stay close to Meteor's and the module is one hook away from
 * working. Hook: a screen-backdrop pass (see the README).
 */
public final class Blur extends MeteorModule {

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final IntSetting strength = settings()
            .integer("strength", "Strength", 1, 20, 5)
            .describedAs("How strong the blur is, Meteor's 1 to 20 levels.");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final IntSetting fadeTime = settings()
            .integer("fade-time", "Fade time", 0, 500, 100)
            .describedAs("How long the blur fades in and out, in milliseconds.");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting inventories = settings().bool("inventories", "Inventories", true);

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting chat = settings().bool("chat", "Chat", false);

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting other = settings().bool("other", "Other screens", true);

    public Blur() {
        super("blur", "Blur", "Blurs the world behind your open screens.", MeteorCategory.RENDER);
    }
}
