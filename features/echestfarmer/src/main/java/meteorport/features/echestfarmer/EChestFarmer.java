package meteorport.features.echestfarmer;

import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.BlockStateView;
import meteorport.game.HitView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.InvUtils;
import meteorport.util.RenderUtils;
import meteorport.util.Rotations;

/**
 * E Chest Farmer: places and breaks end chests to farm obsidian.
 *
 * <p>The port place/breaks the single crosshair-picked target, Meteor's way: the cell the crosshair
 * ray's face opens onto must be air over solid ground, the ender chest slot is selected, the
 * rotations turn toward the spot (PRIORITY_HIGH, placement critical), and the chest goes in
 * through {@code self().useBlock} on the support block's up face. A box marks the target on the
 * world canvas. When the obsidian target is reached the module turns itself off.
 *
 * <p>Known gaps against Meteor 1:1: the breaking half. Meteor breaks the chest right back with
 * a silk-touch pickaxe, which is where the obsidian comes from; the port can place and mark
 * targets, but sending the start/stop destroy sequence needs the block-breaking hook
 * (docs/meteor/PATCHES.md, P-41, Meteor's {@code ClientPlayerInteractionManagerMixin}). Until it
 * lands, break the placed chests by hand and the cycle continues from there.
 */
public final class EChestFarmer extends MeteorModule {

    private static final String ENDER_CHEST = "minecraft:ender_chest";
    private static final String OBSIDIAN = "minecraft:obsidian";

    private final BooleanSetting selfToggle = settings()
            .bool("self-toggle", "Self toggle", false)
            .describedAs("Turns the module off once the obsidian target is reached.");
    private final BooleanSetting ignoreExisting = settings()
            .bool("ignore-existing", "Ignore existing", true)
            .describedAs("Counts only the obsidian mined since the module started.")
            .visibleWhen(selfToggle::get);
    private final IntSetting amount = settings()
            .integer("amount", "Amount", 8, 512, 64)
            .describedAs("How much obsidian to farm before stopping.")
            .visibleWhen(selfToggle::get);

    private int targetX;
    private int targetY;
    private int targetZ;
    private boolean hasTarget;
    private int startCount;

    public EChestFarmer() {
        super(
                "echestfarmer",
                "Ender Chest Farmer",
                "Places and breaks ender chests to farm obsidian.",
                MeteorCategory.WORLD);
        tickEveryTick();
        on(Events.WORLD, this::onWorldRender);
    }

    @Override
    protected void onEnable() {
        hasTarget = false;
        startCount = -1;
    }

    private void onWorldRender(WorldCanvas canvas) {
        if (!hasTarget) {
            return;
        }
        RenderUtils.box(
                canvas,
                targetX,
                targetY,
                targetZ,
                targetX + 1,
                targetY + 1,
                targetZ + 1,
                RenderUtils.withAlpha(0xCC0000, 50),
                RenderUtils.withAlpha(0xCC0000, 255));
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || self.dead() || world == null) {
            return;
        }

        if (selfToggle.get()) {
            int obsidian =
                    ignoreExisting.get() ? carriedObsidian(self) - Math.max(0, startCount) : carriedObsidian(self);
            if (startCount < 0) {
                startCount = carriedObsidian(self);
            }
            if (obsidian >= amount.get()) {
                info("Obsidian target reached.");
                setEnabled(false);
                return;
            }
        }

        int chestSlot = InvUtils.findHotbar(self, ENDER_CHEST);
        if (chestSlot < 0) {
            return;
        }

        int px = (int) Math.floor(self.x());
        int py = (int) Math.floor(self.y());
        int pz = (int) Math.floor(self.z());

        // Meteor place/breaks the crosshair-picked cell: the ray's face opens onto the target.
        HitView hit = self.raycast(4.5f);
        if (!"block".equals(hit.kind())) {
            hasTarget = false;
            return;
        }
        int x = hit.blockX();
        int y = hit.blockY();
        int z = hit.blockZ();
        switch (hit.face()) {
            case "up" -> y++;
            case "down" -> y--;
            case "north" -> z--;
            case "south" -> z++;
            case "west" -> x--;
            case "east" -> x++;
            default -> {
                hasTarget = false;
                return;
            }
        }
        if (x == px && z == pz && (y == py || y == py + 1)) {
            hasTarget = false;
            return; // never inside the player's own body
        }
        BlockStateView cell = world.block(x, y, z);
        BlockStateView below = world.block(x, y - 1, z);
        if (!cell.isAir() || !below.isFullCube()) {
            hasTarget = cell.id().equals(ENDER_CHEST); // keep the box on the placed chest
            if (hasTarget) {
                targetX = x;
                targetY = y;
                targetZ = z;
            }
            return;
        }
        hasTarget = true;
        targetX = x;
        targetY = y;
        targetZ = z;
        InvUtils.select(self, chestSlot);
        Rotations.Rotation aim = Rotations.to(self.x(), self.eyeY(), self.z(), x + 0.5, y, z + 0.5);
        Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_HIGH, 2, false);
        self.useBlock(x, y - 1, z, "up", false);
        self.swingHand(false);
    }

    private int carriedObsidian(SelfView self) {
        int total = 0;
        for (int i = 0; i < 41; i++) {
            if (self.slot(i).itemId().equals(OBSIDIAN)) {
                total += self.slot(i).count();
            }
        }
        return total;
    }
}
