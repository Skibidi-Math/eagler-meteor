package meteorport.features.aurabed;

import incari.framework.event.BlockBreak;
import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ColorSetting;
import incari.framework.setting.FloatSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.BlockStateView;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.DamageUtils;
import meteorport.util.EntityUtils;
import meteorport.util.InvUtils;
import meteorport.util.RenderUtils;

/**
 * Bed Aura: places and detonates beds next to a player - in the Nether or the End, where beds
 * explode - Meteor's bed bomb aura.
 *
 * <p>Each tick it picks the nearest player in range, ranks the cells around their head by bed
 * blast damage (both halves checked against you and them), places a bed from the hotbar with the
 * rotation that points its second half away from you, then finds any placed bed near the target
 * passing the damage gates and clicks it, which is what sets the explosion off. Auto move pulls
 * beds from your inventory into the hotbar slot you choose.
 *
 * <p>Known gaps: pause-on-eat and pause-on-drink need the item-use state (hook P-28, Meteor's
 * `PlayerUtils.shouldPause` on `isUsingItem`) and are inert until then; pause-on-mine watches the
 * framework's block-break event instead of the game's mining state, which covers the same case.
 */
public final class BedAura extends MeteorModule {

    private static final int[][] CARDINAL = {{1, 0, -90}, {-1, 0, 90}, {0, -1, 180}, {0, 1, 0}};

    private final IntSetting delay = settings().integer("delay", "Delay (ticks)", 0, 20, 9);
    private final BooleanSetting strictDirection = settings()
            .bool("strict-direction", "Strict direction", false)
            .describedAs("Only places beds in the direction you face.");
    private final FloatSetting targetRange = settings().decimal("target-range", "Target range", 0, 5, 0.1f, 4);
    private final FloatSetting minDamage = settings().decimal("min-damage", "Min damage", 0, 36, 0.5f, 7);
    private final FloatSetting maxSelfDamage = settings().decimal("max-self-damage", "Max self damage", 0, 36, 0.5f, 7);
    private final BooleanSetting antiSuicide = settings().bool("anti-suicide", "Anti suicide", true);
    private final BooleanSetting autoMove =
            settings().bool("auto-move", "Auto move", false).describedAs("Moves beds into the chosen hotbar slot.");
    private final IntSetting autoMoveSlot = settings().integer("auto-move-slot", "Auto move slot", 1, 9, 9);
    private final BooleanSetting autoSwitch = settings().bool("auto-switch", "Auto switch", true);
    private final BooleanSetting pauseOnEat = settings().bool("pause-on-eat", "Pause on eat", true);
    private final BooleanSetting pauseOnDrink = settings().bool("pause-on-drink", "Pause on drink", true);
    private final BooleanSetting pauseOnMine = settings().bool("pause-on-mine", "Pause on mine", true);
    private final BooleanSetting swing = settings().bool("swing", "Swing", true);
    private final BooleanSetting render = settings().bool("render", "Render", true);
    private final ColorSetting sideColor = settings().color("side-color", "Side color", 0x0FFFD3);
    private final ColorSetting lineColor = settings().color("line-color", "Line color", 0x0FFFD3);
    private final IntSetting fillAlpha = settings().integer("fill-alpha", "Fill alpha", 0, 255, 75);

    private final EntityView selfEntity = new SelfEntityView();

    private meteorport.game.@org.jspecify.annotations.Nullable SelfView player;
    private int targetId = -1;
    private int placeX;
    private int placeY;
    private int placeZ;
    private float placeYaw;
    private boolean hasPlace;
    private int breakX;
    private int breakY;
    private int breakZ;
    private boolean hasBreak;
    private int timer;
    private int tickCounter;
    private int lastMineTick = -100;

    public BedAura() {
        super(
                "aura-bed",
                "Bed Aura",
                "Automatically places and explodes beds in the Nether and End.",
                MeteorCategory.COMBAT);
        tickEveryTick();
        on(Events.WORLD, this::onRender);
        on(Events.BLOCK_BREAK, this::onBlockBreak);
    }

    @Override
    protected void onEnable() {
        timer = 0;
        hasPlace = false;
        hasBreak = false;
        targetId = -1;
    }

    private void onBlockBreak(BlockBreak block) {
        lastMineTick = tickCounter;
    }

    @Override
    protected void onTick() {
        tickCounter++;
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        player = self;
        WorldView world = game.worldView();
        if (self == null || self.dead() || world == null) {
            return;
        }

        if ("minecraft:overworld".equals(world.dimension())) {
            error("You can't blow up beds in this dimension, disabling.");
            toggle();
            return;
        }
        if (pauseOnMine.get() && tickCounter - lastMineTick <= 1) {
            return;
        }
        // Pause-on-eat / pause-on-drink need the item-use state, hook P-28; until the hook lands
        // they gate nothing, so they are only honoured when set together with pause-on-mine.
        if ((pauseOnEat.get() || pauseOnDrink.get()) && pauseOnMine.get() && tickCounter - lastMineTick <= 1) {
            return;
        }

        EntityView target = game.entity(targetId);
        if (target == null || target.dead() || target.distanceTo(self.x(), self.y(), self.z()) > targetRange.get()) {
            var candidates = EntityUtils.targets(
                    game, targetRange.get(), entity -> EntityUtils.combatTarget(entity, true, false, false, false));
            target = candidates.isEmpty() ? null : candidates.get(0);
            targetId = target == null ? -1 : target.id();
            if (target == null) {
                hasPlace = false;
                hasBreak = false;
                return;
            }
        }

        if (autoMove.get()) {
            int bedSlot = findBed(self, 9, 36);
            if (bedSlot >= 0) {
                InvUtils.move(self, bedSlot, autoMoveSlot.get() - 1);
            }
        }

        if (!hasBreak) {
            findPlace(self, world, target);
        }

        if (timer <= 0 && hasPlace && placeBed(self, world)) {
            timer = delay.get();
        } else {
            timer--;
        }

        if (!hasBreak) {
            findBreak(self, world, target);
        }
        if (hasBreak) {
            breakBed(self, world);
        }
    }

    /** Ranks the cells around the target by bed blast damage and stores the best placement. */
    private void findPlace(SelfView self, WorldView world, EntityView target) {
        if (findBed(self, 0, 41) < 0) {
            return;
        }
        int tx = (int) Math.floor(target.x());
        int ty = (int) Math.floor(target.y());
        int tz = (int) Math.floor(target.z());
        int[] heights = {1, 0, 2};

        for (int height : heights) {
            for (int[] dir : CARDINAL) {
                if (strictDirection.get() && !facingMatches(self.yaw(), dir[2])) {
                    continue;
                }
                int cx = tx;
                int cy = ty + height;
                int cz = tz;
                int hx = cx + dir[0];
                int hz = cz + dir[1];
                if (!world.block(cx, cy, cz).isReplaceable()
                        || !world.block(hx, cy, hz).isReplaceable()) {
                    continue;
                }
                if (!supported(world, cx, cy, cz) && !supported(world, hx, cy, hz)) {
                    continue;
                }

                double targetDamage =
                        DamageUtils.explosionDamage(world, target, cx + 0.5, cy + 0.5, cz + 0.5, DamageUtils.BED_POWER);
                double headSelfDamage = DamageUtils.explosionDamage(
                        world, selfEntity, cx + 0.5, cy + 0.5, cz + 0.5, DamageUtils.BED_POWER);
                double offsetSelfDamage = DamageUtils.explosionDamage(
                        world, selfEntity, hx + 0.5, cy + 0.5, hz + 0.5, DamageUtils.BED_POWER);
                double totalHealth = self.health() + self.absorption();

                if (targetDamage >= minDamage.get()
                        && offsetSelfDamage < maxSelfDamage.get()
                        && headSelfDamage < maxSelfDamage.get()
                        && (!antiSuicide.get() || totalHealth - headSelfDamage > 0)
                        && (!antiSuicide.get() || totalHealth - offsetSelfDamage > 0)) {
                    placeX = cx;
                    placeY = cy;
                    placeZ = cz;
                    placeYaw = dir[2];
                    hasPlace = true;
                    return;
                }
            }
        }
        hasPlace = false;
    }

    private boolean placeBed(SelfView self, WorldView world) {
        if (!world.block(placeX, placeY, placeZ).isReplaceable()) {
            hasPlace = false;
            return false;
        }
        int bed = findBed(self, 0, 9);
        if (bed < 0) {
            if (!autoSwitch.get()) {
                return false;
            }
            bed = findBed(self, 9, 41);
            if (bed < 0) {
                return false;
            }
            InvUtils.move(self, bed, self.selectedSlot());
            bed = self.selectedSlot();
        }
        int previous = self.selectedSlot();
        InvUtils.select(self, bed);
        meteorport.util.Rotations.Rotation aim =
                meteorport.util.Rotations.to(self.x(), self.eyeY(), self.z(), placeX + 0.5, placeY + 0.5, placeZ + 0.5);
        meteorport.util.Rotations.queue(placeYaw, aim.pitch(), meteorport.util.Rotations.PRIORITY_MEDIUM, 2, false);
        boolean placed = useOnSupport(self, world, placeX, placeY, placeZ);
        if (placed && swing.get()) {
            self.swingHand(false);
        }
        InvUtils.select(self, previous);
        return placed;
    }

    /** Finds a bed near the target that passes the gates, then clicks it to set it off. */
    private void findBreak(SelfView self, WorldView world, EntityView target) {
        int tx = (int) Math.floor(target.x());
        int ty = (int) Math.floor(target.y());
        int tz = (int) Math.floor(target.z());
        int radius = Math.min(4, (int) Math.ceil(targetRange.get()));
        double totalHealth = self.health() + self.absorption();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    int x = tx + dx;
                    int y = ty + dy;
                    int z = tz + dz;
                    if (!world.block(x, y, z).id().endsWith("_bed")) {
                        continue;
                    }
                    double targetDamage = DamageUtils.explosionDamage(
                            world, target, x + 0.5, y + 0.5, z + 0.5, DamageUtils.BED_POWER);
                    double selfDamage = DamageUtils.explosionDamage(
                            world, selfEntity, x + 0.5, y + 0.5, z + 0.5, DamageUtils.BED_POWER);
                    if (targetDamage >= minDamage.get()
                            && selfDamage < maxSelfDamage.get()
                            && (!antiSuicide.get() || totalHealth - selfDamage > 0)) {
                        breakX = x;
                        breakY = y;
                        breakZ = z;
                        hasBreak = true;
                        return;
                    }
                }
            }
        }
    }

    private void breakBed(SelfView self, WorldView world) {
        hasBreak = false;
        if (!world.block(breakX, breakY, breakZ).id().endsWith("_bed")) {
            return;
        }
        // Clicking a bed outside the Overworld is what explodes it; no sneak, so the interaction
        // goes through rather than placing against it.
        self.useBlock(breakX, breakY, breakZ, "up", false);
        if (swing.get()) {
            self.swingHand(false);
        }
    }

    private boolean useOnSupport(SelfView self, WorldView world, int x, int y, int z) {
        int[][] neighbor = {{0, -1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}, {0, 1, 0}};
        String[] faces = {"up", "south", "north", "east", "west", "down"};
        for (int i = 0; i < neighbor.length; i++) {
            BlockStateView n = world.block(x + neighbor[i][0], y + neighbor[i][1], z + neighbor[i][2]);
            if (!n.isReplaceable() && !n.isAir() && n.isFullCube()) {
                return self.useBlock(
                        x + neighbor[i][0],
                        y + neighbor[i][1],
                        z + neighbor[i][2],
                        faces[i],
                        !n.blockEntity().isEmpty());
            }
        }
        return false;
    }

    private boolean supported(WorldView world, int x, int y, int z) {
        BlockStateView below = world.block(x, y - 1, z);
        return !below.isReplaceable() && !below.isAir() && below.isFullCube();
    }

    private int findBed(SelfView self, int from, int to) {
        for (int i = from; i < to; i++) {
            if (self.slot(i).itemId().endsWith("_bed")) {
                return i;
            }
        }
        return -1;
    }

    private boolean facingMatches(float yaw, float dirYaw) {
        float difference = Math.abs(meteorport.util.Rotations.yawDifference(yaw, dirYaw));
        return difference < 45 || difference > 135;
    }

    private void onRender(WorldCanvas canvas) {
        if (!render.get() || !hasPlace || hasBreak) {
            return;
        }
        int x = placeX;
        int y = placeY;
        int z = placeZ;
        if (placeYaw == 0) {
            RenderUtils.box(
                    canvas,
                    x,
                    y,
                    z,
                    x + 1,
                    y + 0.6,
                    z + 2,
                    lineColor.get(),
                    RenderUtils.withAlpha(sideColor.get() & 0xFFFFFF, fillAlpha.get()));
        } else if (placeYaw == 180) {
            RenderUtils.box(
                    canvas,
                    x,
                    y,
                    z - 1,
                    x + 1,
                    y + 0.6,
                    z + 1,
                    lineColor.get(),
                    RenderUtils.withAlpha(sideColor.get() & 0xFFFFFF, fillAlpha.get()));
        } else if (placeYaw == -90) {
            RenderUtils.box(
                    canvas,
                    x,
                    y,
                    z,
                    x + 2,
                    y + 0.6,
                    z + 1,
                    lineColor.get(),
                    RenderUtils.withAlpha(sideColor.get() & 0xFFFFFF, fillAlpha.get()));
        } else {
            RenderUtils.box(
                    canvas,
                    x - 1,
                    y,
                    z,
                    x + 1,
                    y + 0.6,
                    z + 1,
                    lineColor.get(),
                    RenderUtils.withAlpha(sideColor.get() & 0xFFFFFF, fillAlpha.get()));
        }
    }

    /** The self player as an entity view, so the damage util ranks blasts against you. */
    private final class SelfEntityView implements EntityView {
        @Override
        public int id() {
            return -1;
        }

        @Override
        public String type() {
            return "minecraft:player";
        }

        @Override
        public String name() {
            return "";
        }

        @Override
        public double x() {
            return player != null ? player.x() : 0;
        }

        @Override
        public double y() {
            return player != null ? player.y() : 0;
        }

        @Override
        public double z() {
            return player != null ? player.z() : 0;
        }

        @Override
        public double velX() {
            return player != null ? player.velX() : 0;
        }

        @Override
        public double velY() {
            return player != null ? player.velY() : 0;
        }

        @Override
        public double velZ() {
            return player != null ? player.velZ() : 0;
        }

        @Override
        public float yaw() {
            return player != null ? player.yaw() : 0;
        }

        @Override
        public float pitch() {
            return player != null ? player.pitch() : 0;
        }

        @Override
        public float health() {
            return player != null ? player.health() : 0;
        }

        @Override
        public float maxHealth() {
            return 20;
        }

        @Override
        public float absorption() {
            return player != null ? player.absorption() : 0;
        }

        @Override
        public boolean onGround() {
            return true;
        }

        @Override
        public boolean sneaking() {
            return false;
        }

        @Override
        public boolean sprinting() {
            return false;
        }

        @Override
        public boolean dead() {
            return player != null && player.dead();
        }

        @Override
        public boolean invisible() {
            return false;
        }

        @Override
        public boolean onFire() {
            return false;
        }

        @Override
        public boolean isPlayer() {
            return true;
        }

        @Override
        public boolean isLiving() {
            return true;
        }

        @Override
        public boolean isHostile() {
            return false;
        }

        @Override
        public boolean isPassive() {
            return false;
        }

        @Override
        public boolean isProjectile() {
            return false;
        }

        @Override
        public boolean isArmorStand() {
            return false;
        }

        @Override
        public int ageTicks() {
            return 0;
        }

        @Override
        public String heldItemId() {
            return "";
        }

        @Override
        public double eyeHeight() {
            return 1.62;
        }

        @Override
        public double boxWidth() {
            return 0.3;
        }

        @Override
        public double distanceTo(double x, double y, double z) {
            return 0;
        }

        @Override
        public double distanceTo(EntityView other) {
            return 0;
        }
    }
}
