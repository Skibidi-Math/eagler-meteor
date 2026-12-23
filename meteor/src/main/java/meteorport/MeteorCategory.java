package meteorport;

import incari.framework.Category;

/**
 * Meteor's module families, mapped onto Incari's menu categories. The meteor menu (Right Shift)
 * lists the port's modules under these groups; the incari menu (Enter) lists the client's own
 * and hides the port's, so the two menus stay separate (Module.isMeteorPort).
 */
public enum MeteorCategory {
    /** Meteor's Combat family: killing, aiming, totals. */
    COMBAT(Category.COMBAT),
    /** Meteor's Movement family: flying, speed, steps. */
    MOVEMENT(Category.MOVEMENT),
    /** Meteor's Render family, listed under Visual. */
    RENDER(Category.VISUAL),
    /** Meteor's Player family: eating, mining, inventory. */
    PLAYER(Category.UTILITY),
    /** Meteor's World family: mining, building, farming. */
    WORLD(Category.UTILITY),
    /** Meteor's Misc family, listed under Utility. */
    MISC(Category.UTILITY),
    /**
     * The packet tools: not a Meteor family, but the mods' own (DupersUnited's Glitcha/Exploit
     * packet work, UI Utils' firewall and fabricate). The menu gives them their own Packet group.
     */
    PACKET(Category.PACKET),
    /** A HUD element module (Meteor's hud family), listed under HUD. */
    HUD(Category.HUD);

    private final Category framework;

    MeteorCategory(Category framework) {
        this.framework = framework;
    }

    /** The menu category this family lists under. */
    public Category framework() {
        return framework;
    }
}
