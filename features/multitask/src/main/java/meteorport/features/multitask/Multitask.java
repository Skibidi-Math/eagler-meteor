package meteorport.features.multitask;

import incari.framework.setting.BooleanSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Multitask: lets you use items and attack at the same time.
 *
 * <p>Meteor's mixin lets the game's attack go through while an item is being used, so you can eat
 * and swing at once. The port can't lift the game's own refusal yet (docs/meteor/PATCHES.md, P-41
 * mining control: the attack-while-using guard sits in the client's item use logic, which the
 * facade doesn't reach), so the module carries its setting and a query the adapter will use once
 * the hook lands.
 */
public final class Multitask extends MeteorModule {

    private final BooleanSetting attackingEntities = settings()
            .bool("attacking-entities", "Attacking entities", true)
            .describedAs("Lets you attack entities while using an item.");

    public Multitask() {
        super("multitask", "Multitask", "Lets you use items and attack at the same time.", MeteorCategory.PLAYER);
    }

    /** Whether attacks should go through while an item is in use; the adapter reads this. */
    public boolean attackingEntities() {
        return isEnabled() && attackingEntities.get();
    }
}
