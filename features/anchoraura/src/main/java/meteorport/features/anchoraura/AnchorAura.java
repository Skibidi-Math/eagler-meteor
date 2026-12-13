package meteorport.features.anchoraura;

import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ColorSetting;
import incari.framework.setting.FloatSetting;
import incari.framework.setting.IntSetting;
import java.util.HashSet;
import java.util.Set;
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
import meteorport.util.Rotations;

/**
 * Anchor Aura: places respawn anchors next to a player, charges them with glowstone and sets
 * them off, outside the Nether where anchors explode, Meteor's anchor bomb aura.
 *
 * <p>Each tick it ranks the cells around you: existing anchors whose blast passes the damage
 * gates become break candidates; replaceable cells do, when place is on and you carry an anchor
 * and glowstone. Breaks run a charge-then-fire state machine per anchor - the charge is a
 * glowstone click on the anchor, the fire is any other item's click, both plain interactions -
 * with the charge and break delays between them. Places respect the place delay, the air-place
 * toggle and entity overlap, and put the previous hotbar slot back when swap back is on.
 *
 * <p>Known gaps: the facade cannot read the anchor's charge count (hook P-29, Meteor reads the
 * `RESPAWN_ANCHOR_CHARGES` property), so the module tracks charged anchors itself; a charge lost
 * to a desync is re-attempted harmlessly. Pause-on-use is inert until hook P-28.
 */
public final class AnchorAura extends MeteorModule {

    private final FloatSetting targetRange = settings().decimal("target-range", "Target range", 0, 16, 0.1f, 10);
    private final FloatSetting minDamage = settings().decimal("min-damage", "Min damage", 0, 36, 0.5f, 7);
    private final FloatSetting maxSelfDamage = settings().decimal("max-self-damage", "Max self damage", 0, 36, 0.5f, 7);
    private final BooleanSetting antiSuicide = settings().bool("anti-suicide", "Anti suicide", true);
    private final BooleanSetting swapBack = settings().bool("swap-back", "Swap back", true);
    private final BooleanSetting rotate = settings().bool("rotate", "Rotate", true);
    private final BooleanSetting place = settings().bool("place", "Place", true);
    private final IntSetting placeDelay = settings().integer("place-delay", "Place delay (ticks)", 0, 10, 5);
    private final FloatSetting placeRange = settings().decimal("place-range", "Place range", 0, 6, 0.1f, 4);
    private final FloatSetting placeWallsRange = settings().decimal("walls-range", "Place walls range", 0, 6, 0.1f, 4);
    private final BooleanSetting airPlace = settings().bool("air-place", "Air place", true);
    private final IntSetting chargeDelay = settings().integer("charge-delay", "Charge delay (ticks)", 0, 10, 1);
    private final IntSetting breakDelay = settings().integer("break-delay", "Break delay (ticks)", 0, 10, 1);
    private final FloatSetting breakRange = settings().decimal("break-range", "Break range", 0, 6, 0.1f, 4.5f);
    private final FloatSetting breakWallsRange =
            settings().decimal("break-walls-range", "Break walls range", 0, 6, 0.1f, 4.5f);
    private final BooleanSetting pauseOnMine = settings().bool("pause-on-mine", "Pause on mine", false);
    private final BooleanSetting swing = settings().bool("swing", "Swing", true);
    private final BooleanSetting render = settings().bool("render", "Render", true);
    private final ColorSetting sideColor = settings().color("side-color", "Side color", 0x0FFFD3);
    private final ColorSetting lineColor = settings().color("line-color", "Line color", 0x0FFFD3);
    private final IntSetting fillAlpha = settings().integer("fill-alpha", "Fill alpha", 0, 255, 40);

    private final Set<Long> charged = new HashSet<>();
    private int targetId = -1;
    private int placeDelayLeft;
    private int chargeDelayLeft;
    private int breakDelayLeft;
    private int bestPlaceX;
    private int bestPlaceY;
    private int bestPlaceZ;
    private double bestPlaceDamage;
    private int bestBreakX;
    private int bestBreakY;
    private int bestBreakZ;
    private double bestBreakDamage;
    private int renderX;
    private int renderY;
    private int renderZ;
    private boolean renderValid;
    private int tickCounter;
    private int lastMineTick = -100;

    public AnchorAura() {
        super(
                "anchoraura",
                "Anchor Aura",
                "Automatically places and breaks Respawn Anchors to harm entities.",
                MeteorCategory.COMBAT);
        tickEveryTick();
        on(Events.WORLD, this::onRender);
        on(Events.BLOCK_BREAK, block -> lastMineTick = tickCounter);
    }

    @Override
    protected void onEnable() {
        charged.clear();
        placeDelayLeft = placeDelay.get();
        chargeDelayLeft = 0;
        breakDelayLeft = 0;
        targetId = -1;
        renderValid = false;
    }

    @Override
    protected void onTick() {
        tickCounter++;
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || self.dead() || world == null) {
            return;
        }

        if ("minecraft:the_nether".equals(world.dimension())) {
            error("You can't blow up respawn anchors in this dimension, disabling.");
            toggle();
            return;
        }
        if (pauseOnMine.get() && tickCounter - lastMineTick <= 1) {
            return;
        }

        EntityView target = game.entity(targetId);
        if (target == null || target.dead() || target.distanceTo(self.x(), self.y(), self.z()) > targetRange.get()) {
            var candidates = EntityUtils.targets(
                    game, targetRange.get(), entity -> EntityUtils.combatTarget(entity, true, false, false, false));
            target = candidates.isEmpty() ? null : candidates.get(0);
            targetId = target == null ? -1 : target.id();
            if (target == null) {
                renderValid = false;
                return;
            }
        }

        bestPlaceDamage = 0;
        bestBreakDamage = 0;
        scanCells(game, self, world, target);

        renderValid = false;
        if (bestBreakDamage > 0) {
            renderX = bestBreakX;
            renderY = bestBreakY;
            renderZ = bestBreakZ;
            renderValid = true;
            doBreak(self);
        } else if (bestPlaceDamage > 0
                && place.get()
                && InvUtils.findHotbar(self, "minecraft:respawn_anchor") >= 0
                && InvUtils.findHotbar(self, "minecraft:glowstone") >= 0) {
            renderX = bestPlaceX;
            renderY = bestPlaceY;
            renderZ = bestPlaceZ;
            renderValid = true;
            doPlace(self, world);
        }
    }

    private void scanCells(MeteorGame game, SelfView self, WorldView world, EntityView target) {
        int radius = (int) Math.ceil(Math.max(placeRange.get(), breakRange.get()));
        int px = (int) Math.floor(self.x());
        int py = (int) Math.floor(self.y());
        int pz = (int) Math.floor(self.z());
        double totalHealth = self.health() + self.absorption();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -1; dy <= 3; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    int x = px + dx;
                    int y = py + dy;
                    int z = pz + dz;
                    boolean isAnchor = world.block(x, y, z).id().equals("minecraft:respawn_anchor");
                    double baseRange = isAnchor ? breakRange.get() : placeRange.get();
                    double wallsRange = isAnchor ? breakWallsRange.get() : placeWallsRange.get();
                    double ddx = x + 0.5 - self.x();
                    double ddy = y + 0.5 - self.eyeY();
                    double ddz = z + 0.5 - self.z();
                    double distance = Math.sqrt(ddx * ddx + ddy * ddy + ddz * ddz);
                    if (distance > baseRange) {
                        continue;
                    }
                    meteorport.game.HitView hit = world.raycast(
                            self.x(), self.eyeY(), self.z(), ddx, ddy, ddz, Math.max(0.1, distance - 0.05));
                    if (!"miss".equals(hit.kind()) && distance > wallsRange) {
                        continue;
                    }
                    if (!isAnchor) {
                        if (!world.block(x, y, z).isReplaceable()
                                || (!airPlace.get() && isAirPlace(world, x, y, z))
                                || entityBlocking(game, x, y, z)) {
                            continue;
                        }
                    }
                    double selfDamage = DamageUtils.explosionDamage(
                            world, entityView(self), x + 0.5, y + 0.5, z + 0.5, DamageUtils.BED_POWER);
                    double targetDamage = DamageUtils.explosionDamage(
                            world, target, x + 0.5, y + 0.5, z + 0.5, DamageUtils.BED_POWER);
                    if (targetDamage < minDamage.get()
                            || (antiSuicide.get() && selfDamage > maxSelfDamage.get())
                            || (antiSuicide.get() && totalHealth - selfDamage <= 0)) {
                        continue;
                    }
                    if (isAnchor) {
                        if (targetDamage > bestBreakDamage) {
                            bestBreakDamage = targetDamage;
                            bestBreakX = x;
                            bestBreakY = y;
                            bestBreakZ = z;
                        }
                    } else if (targetDamage > bestPlaceDamage) {
                        bestPlaceDamage = targetDamage;
                        bestPlaceX = x;
                        bestPlaceY = y;
                        bestPlaceZ = z;
                    }
                }
            }
        }
    }

    private void doBreak(SelfView self) {
        long key = key(bestBreakX, bestBreakY, bestBreakZ);
        if (rotate.get()) {
            Rotations.Rotation aim =
                    Rotations.to(self.x(), self.eyeY(), self.z(), bestBreakX + 0.5, bestBreakY + 0.5, bestBreakZ + 0.5);
            Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_MEDIUM, 1, false);
        }
        if (!charged.contains(key)) {
            if (chargeDelayLeft++ < chargeDelay.get()) {
                return;
            }
            int glowstone = InvUtils.findHotbar(self, "minecraft:glowstone");
            if (glowstone < 0) {
                return;
            }
            int previous = self.selectedSlot();
            InvUtils.select(self, glowstone);
            self.useBlock(bestBreakX, bestBreakY, bestBreakZ, "up", false);
            if (swing.get()) {
                self.swingHand(false);
            }
            if (swapBack.get()) {
                InvUtils.select(self, previous);
            }
            chargeDelayLeft = 0;
            charged.add(key);
        } else {
            if (breakDelayLeft++ < breakDelay.get()) {
                return;
            }
            int item = -1;
            for (int i = 0; i < 9; i++) {
                if (!"minecraft:glowstone".equals(self.slot(i).itemId())) {
                    item = i;
                    break;
                }
            }
            if (item < 0) {
                return;
            }
            int previous = self.selectedSlot();
            InvUtils.select(self, item);
            self.useBlock(bestBreakX, bestBreakY, bestBreakZ, "up", false);
            if (swing.get()) {
                self.swingHand(false);
            }
            if (swapBack.get()) {
                InvUtils.select(self, previous);
            }
            breakDelayLeft = 0;
            charged.remove(key);
        }
    }

    private void doPlace(SelfView self, WorldView world) {
        if (placeDelayLeft++ < placeDelay.get()) {
            return;
        }
        if (!world.block(bestPlaceX, bestPlaceY, bestPlaceZ).isReplaceable()) {
            return;
        }
        int anchor = InvUtils.findHotbar(self, "minecraft:respawn_anchor");
        if (anchor < 0) {
            return;
        }
        if (rotate.get()) {
            Rotations.Rotation aim =
                    Rotations.to(self.x(), self.eyeY(), self.z(), bestPlaceX + 0.5, bestPlaceY + 0.5, bestPlaceZ + 0.5);
            Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_MEDIUM, 1, false);
        }
        int previous = self.selectedSlot();
        InvUtils.select(self, anchor);
        int[][] neighbor = {{0, -1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}, {0, 1, 0}};
        String[] faces = {"up", "south", "north", "east", "west", "down"};
        for (int i = 0; i < neighbor.length; i++) {
            BlockStateView n =
                    world.block(bestPlaceX + neighbor[i][0], bestPlaceY + neighbor[i][1], bestPlaceZ + neighbor[i][2]);
            if (!n.isReplaceable() && !n.isAir() && n.isFullCube()) {
                self.useBlock(
                        bestPlaceX + neighbor[i][0],
                        bestPlaceY + neighbor[i][1],
                        bestPlaceZ + neighbor[i][2],
                        faces[i],
                        !n.blockEntity().isEmpty());
                break;
            }
        }
        if (swapBack.get()) {
            InvUtils.select(self, previous);
        }
        placeDelayLeft = 0;
    }

    private boolean isAirPlace(WorldView world, int x, int y, int z) {
        int[][] neighbor = {{0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}};
        for (int[] n : neighbor) {
            if (!world.block(x + n[0], y + n[1], z + n[2]).isReplaceable()) {
                return false;
            }
        }
        return true;
    }

    private boolean entityBlocking(MeteorGame game, int x, int y, int z) {
        for (EntityView entity : game.entities()) {
            if (entity.dead()) {
                continue;
            }
            double half = Math.max(0.3, entity.boxWidth());
            if (Math.abs(entity.x() - (x + 0.5)) >= 0.5 + half || Math.abs(entity.z() - (z + 0.5)) >= 0.5 + half) {
                continue;
            }
            if (entity.y() >= y + 1 || entity.y() + entity.eyeHeight() + 0.2 <= y) {
                continue;
            }
            return true;
        }
        return false;
    }

    private EntityView entityView(SelfView self) {
        return new PredictedView(self.x(), self.y(), self.z(), self.health(), self.absorption(), self.dead());
    }

    private record PredictedView(double x, double y, double z, float health, float absorption, boolean dead)
            implements EntityView {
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
        public double velX() {
            return 0;
        }

        @Override
        public double velY() {
            return 0;
        }

        @Override
        public double velZ() {
            return 0;
        }

        @Override
        public float yaw() {
            return 0;
        }

        @Override
        public float pitch() {
            return 0;
        }

        @Override
        public float maxHealth() {
            return 20;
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

    private static long key(int x, int y, int z) {
        return ((long) x & 0x3FFFFFF) << 38 | ((long) z & 0x3FFFFFF) << 12 | (long) (y & 0xFFF);
    }

    private void onRender(WorldCanvas canvas) {
        if (!render.get() || !renderValid) {
            return;
        }
        RenderUtils.box(
                canvas,
                renderX,
                renderY,
                renderZ,
                renderX + 1,
                renderY + 1,
                renderZ + 1,
                lineColor.get(),
                RenderUtils.withAlpha(sideColor.get() & 0xFFFFFF, fillAlpha.get()));
    }
}
