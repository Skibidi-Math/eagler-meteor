package meteorport.features.nametags;

import incari.framework.event.Events;
import incari.framework.event.OverlayListener;
import incari.framework.game.ItemView;
import incari.framework.hud.Tone;
import incari.framework.hud.WorldOverlay;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ColorSetting;
import incari.framework.setting.FloatSetting;
import java.util.HashMap;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.SelfView;

/**
 * Nametags: draws its own tags over the entities you choose, Meteor's Nametags.
 *
 * <p>The tick pass builds each visible entity's lines once (name, health with its color, the
 * distance in blocks) into a small cache the frame pass only reads, so the render loop builds no
 * strings. The frame pass projects each entity's tag anchor with the overlay's projection, scales
 * the tag down as it goes away like the game's own tags do, and draws the background, the lines
 * and, for players, the held item's icon through the overlay canvas.
 *
 * <p>Known gaps against Meteor 1:1: the entity-type list becomes group toggles; other players'
 * ping, gamemode and armor rows need a wider entity view than the facade gives (only the held
 * main-hand item is known); enchantment and durability lines under the items are the same gap;
 * and friends' names draw in the normal color, since the friend color hook is the friend list's.
 */
public final class Nametags extends MeteorModule implements OverlayListener {

    private static final float[] PROJECTED = new float[3];

    /** One entity's lines, rebuilt on the tick, read on the frame. */
    private static final class Tag {
        String name = "";
        String health = "";
        int healthArgb;
        String distance = "";
        String itemId = "";
    }

    private final HashMap<Integer, Tag> tags = new HashMap<>();

    private final FloatSetting range =
            settings().decimal("range", "Range", 0, 256, 1, 64).describedAs("How far away a tagged entity may be.");
    private final BooleanSetting players = settings().bool("players", "Players", true);
    private final BooleanSetting animals = settings().bool("animals", "Animals", false);
    private final BooleanSetting monsters = settings().bool("monsters", "Monsters", true);
    private final BooleanSetting others = settings().bool("others", "Other living things", false);
    private final BooleanSetting ignoreSelf = settings().bool("ignore-self", "Ignore self", true);
    private final BooleanSetting health = settings().bool("health", "Health", true);
    private final BooleanSetting distance = settings().bool("distance", "Distance", true);
    private final BooleanSetting items =
            settings().bool("items", "Held item", true).describedAs("Draws the entity's held item beside the tag.");
    private final FloatSetting scale = settings().decimal("scale", "Scale", 0.1f, 3, 0.1f, 1.1f);
    private final ColorSetting background =
            settings().add(new ColorSetting("background", "Background", 0x4B000000, true));
    private final ColorSetting nameColor = settings().add(new ColorSetting("name-color", "Name", 0xFFFFFFFF, true));

    public Nametags() {
        super("nametags", "Nametags", "Draws its own tags over players, mobs and items.", MeteorCategory.RENDER);
        tickEveryTick();
        on(Events.OVERLAY, this);
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null) {
            tags.clear();
            return;
        }
        tags.clear();
        double maxRange = range.get();
        for (EntityView entity : game.entities()) {
            if (entity.dead() || !drawn(entity) || (ignoreSelf.get() && isSelf(entity, self))) {
                continue;
            }
            double dist = entity.distanceTo(self.x(), self.y(), self.z());
            if (dist > maxRange) {
                continue;
            }
            Tag tag = new Tag();
            tag.name = entity.name();
            if (health.get() && entity.isLiving()) {
                float total = entity.health() + entity.absorption();
                tag.health = total > 0 ? String.valueOf(round(total)) : "";
                float max = entity.maxHealth() > 0 ? entity.maxHealth() : 20;
                float share = total / max;
                tag.healthArgb = share <= 0.333f ? 0xFFFF1919 : share <= 0.666f ? 0xFFFF6919 : 0xFF19FC19;
            }
            if (distance.get()) {
                tag.distance = Math.round(dist) + " m";
            }
            if (items.get() && !entity.heldItemId().isEmpty()) {
                tag.itemId = entity.heldItemId();
            }
            tags.put(entity.id(), tag);
        }
    }

    private boolean drawn(EntityView entity) {
        if (entity.isPlayer()) {
            return players.get();
        }
        if (entity.isHostile()) {
            return monsters.get();
        }
        if (entity.isPassive()) {
            return animals.get();
        }
        return others.get();
    }

    @Override
    public void onOverlay(WorldOverlay overlay) {
        MeteorGame game = meteor();
        if (game == null || game.self() == null || tags.isEmpty()) {
            return;
        }
        for (EntityView entity : game.entities()) {
            Tag tag = tags.get(entity.id());
            if (tag == null) {
                continue;
            }
            if (!overlay.project(entity.x(), entity.y() + entity.eyeHeight() + 0.5, entity.z(), PROJECTED)) {
                continue;
            }
            float dist = PROJECTED[2];
            // Meteor's tags stay constant-apparent-size (scale grows with distance), not
            // vanilla's shrink-away; the projection already scales, so only the user's
            // scale setting applies.
            float factor = Math.min(2.5f, 8f / Math.max(4f, dist)) * scale.get();
            overlay.push(PROJECTED[0], PROJECTED[1], factor);
            try {
                drawTag(overlay, game, tag);
            } finally {
                overlay.pop();
            }
        }
    }

    private void drawTag(WorldOverlay overlay, MeteorGame game, Tag tag) {
        int lineHeight = overlay.lineHeight();
        int nameWidth = overlay.textWidth(tag.name);
        int healthWidth = tag.health.isEmpty() ? 0 : overlay.textWidth(tag.health);
        int distanceWidth = tag.distance.isEmpty() ? 0 : overlay.textWidth(tag.distance);
        int width =
                4 + nameWidth + (healthWidth == 0 ? 0 : 6 + healthWidth) + (distanceWidth == 0 ? 0 : 6 + distanceWidth);
        int height = lineHeight + 4;
        ItemView held = tag.itemId.isEmpty() ? null : game.item(tag.itemId);
        if (held != null && !held.isEmpty()) {
            height += 18;
            width = Math.max(width, 18 + 4);
        }
        overlay.fill(-width / 2 - 2, -height, width + 4, height, background.get());
        int x = -width / 2;
        int y = -height + 3;
        overlay.text(tag.name, x, y, nameColor.get());
        x += nameWidth + 6;
        if (healthWidth > 0) {
            overlay.text(tag.health, x, y, tag.healthArgb);
            x += healthWidth + 6;
        }
        if (distanceWidth > 0) {
            overlay.text(tag.distance, x, y, Tone.MUTED);
        }
        if (held != null && !held.isEmpty()) {
            overlay.item(held, -width / 2 + 2, -18 + 1, true);
        }
    }

    /** The health to one decimal, without trailing zeros. */
    private static String round(float value) {
        int tenth = Math.round(value * 10);
        return tenth % 10 == 0 ? String.valueOf(tenth / 10) : tenth / 10 + "." + tenth % 10;
    }

    /** Whether the entity is the local player's own body the client still lists. */
    private static boolean isSelf(EntityView entity, SelfView self) {
        return entity.isPlayer()
                && Math.abs(entity.x() - self.x()) < 0.01
                && Math.abs(entity.y() - self.y()) < 0.01
                && Math.abs(entity.z() - self.z()) < 0.01;
    }
}
