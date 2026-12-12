package incari.framework;

import incari.framework.lang.Lang;

/**
 * A button a module puts on the title screen, and a tile it puts in Incari Settings, while it's on
 * (Replay's "Replays"). The client lays them out in its menus' style.
 *
 * @param id unique among the module's buttons; stable
 * @param label what the button says, in English ({@link #label()} gives it translated)
 * @param description one sentence for its Incari Settings tile, in English ({@link #description()}
 *     gives it translated)
 * @param icon the client's icon for it, by name ("camera", "palette"); the client may have none
 * @param action what pressing it does; game thread
 */
public record MenuButton(String id, String label, String description, String icon, Runnable action) {

    /** What the button says, in the player's language. */
    @Override
    public String label() {
        return Lang.tr(label);
    }

    /** What its tile says under the label, in the player's language. */
    @Override
    public String description() {
        return Lang.tr(description);
    }
}
