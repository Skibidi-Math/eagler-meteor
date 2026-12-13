package meteorport.features.itemphysics;

import incari.framework.setting.BooleanSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Item Physics: drops the ground items into real poses, Meteor's ItemPhysics.
 *
 * <p>The setting mirrors Meteor's: a random rotation for every item, so a spill of items doesn't
 * read as copies of one another.
 *
 * <p>Known gaps against Meteor 1:1: the physics. Meteor cancels the item entity's flat
 * billboard draw and re-renders each item's model standing on its edge, lowered, rotated at
 * random and floating off the ground in water, through its item-render event and transformation
 * hooks. The facade has no item-entity render hook — no draw to cancel, no pose stack to touch,
 * no model quads to measure. The setting is kept so profiles stay close to Meteor's and the
 * module is ready when the hook lands. Hooks: the item-entity render event and the
 * transformation pass Meteor mixins into (see the README).
 */
public final class ItemPhysics extends MeteorModule {

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting randomRotation = settings()
            .bool("random-rotation", "Random rotation", true)
            .describedAs("Adds a random rotation to every item on the ground.");

    public ItemPhysics() {
        super(
                "item-physics",
                "Item Physics",
                "Applies physics to the items lying on the ground.",
                MeteorCategory.RENDER);
    }
}
