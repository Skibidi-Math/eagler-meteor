package meteorport.features.sneak;

import incari.framework.event.Events;
import incari.framework.event.MovementInput;
import incari.framework.setting.ChoiceSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Sneak: sneaks for you, Meteor's way.
 *
 * <p>While the module is on, the sneak key is latched down every tick, so you crouch and walk
 * slowly without holding anything - the vanilla path, exactly what Meteor's Vanilla mode does.
 * Releasing the module releases the key, since the port only changes the key inside the tick.
 *
 * <p>Known gap against Meteor 1:1: Packet mode sends the sneak command packets without crouching
 * your client, which needs packet construction (PATCHES, P-09) - choosing it runs the vanilla
 * behaviour instead. Meteor also skips sneaking while the fly ability is on; the facade can't
 * read that flag yet (P-17), so the module sneaks in creative flight too.
 */
public final class Sneak extends MeteorModule {

    private enum Mode {
        /** Hold the sneak key, the visible way. */
        Vanilla,
        /** Sneak command packets only (needs P-09; falls back to vanilla here). */
        Packet
    }

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final ChoiceSetting<Mode> mode = settings()
            .choice("mode", "Mode", Mode.values(), Mode.Vanilla, value -> switch (value) {
                case Vanilla -> "Vanilla";
                case Packet -> "Packet";
            });

    public Sneak() {
        super("sneak", "Sneak", "Sneaks for you.", MeteorCategory.MOVEMENT);
        on(Events.MOVEMENT, this::onMovementInput);
    }

    private void onMovementInput(MovementInput input) {
        // Packet mode falls back to vanilla until hook P-09 (packet construction) lands.
        input.setSneak(true);
    }
}
