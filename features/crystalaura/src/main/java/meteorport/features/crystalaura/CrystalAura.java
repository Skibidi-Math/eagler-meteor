package meteorport.features.crystalaura;

import incari.framework.setting.BooleanSetting;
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
import meteorport.util.Rotations;

/**
 * Crystal Aura: places end crystals on the position that hurts the target most and breaks them,
 * Meteor's flagship 2b2t module.
 *
 * <p>Break side: the nearest {@code minecraft:end_crystal} entity inside the break range is
 * attacked when the blast would deal at least the minimum damage to a target while staying under
 * the self-damage cap (auto face-place relaxes the minimum when the best target is boxed into a
 * hole). Place side: the port scans the cells around the target's feet for a support block
 * (obsidian or bedrock, or any cell {@code support} may fill with obsidian) whose top cell is
 * free, ranks the crystal positions by {@link DamageUtils#explosionDamage}, and places via the
 * facade's block use with the crystal item selected, rotations queued at combat priority.
 *
 * <p>Known gaps against Meteor 1:1: damage ignores the target's armor and blast protection (the
 * entity armor read is docs/meteor/PATCHES.md, P-25), so rankings are raw-damage; the offhand
 * crystal slot isn't used (hotbar selection only); no packet-place ordering, yaw-step rotations,
 * 1.12 placement, pause groups or render; anticheat timing is simplified to plain delays.
 */
public final class CrystalAura extends MeteorModule {

    private static final String CRYSTAL = "minecraft:end_crystal";
    private static final int[][] NEIGHBOURS = {{0, -1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}};
    private static final String[] FACES = {"up", "south", "north", "east", "west"};

    private final FloatSetting targetRange = settings().decimal("target-range", "Target range", 0, 10, 0.5f, 8);
    private final FloatSetting placeRange = settings().decimal("place-range", "Place range", 0, 6, 0.1f, 4.5f);
    private final FloatSetting breakRange = settings().decimal("break-range", "Break range", 0, 6, 0.1f, 4.5f);
    private final FloatSetting minDamage = settings().decimal("min-damage", "Min damage", 0, 20, 0.5f, 4);
    private final FloatSetting maxSelfDamage = settings().decimal("max-self-damage", "Max self damage", 0, 36, 0.5f, 8);
    private final BooleanSetting antiSuicide = settings().bool("anti-suicide", "Anti suicide", true);
    private final BooleanSetting facePlace = settings()
            .bool("face-place", "Face place", true)
            .describedAs("Relaxes the damage floor against targets boxed into a hole.");
    private final BooleanSetting support = settings()
            .bool("support", "Support", false)
            .describedAs("Places obsidian support under the crystal when needed.");
    private final BooleanSetting players = settings().bool("players", "Players", true);
    private final BooleanSetting monsters = settings().bool("monsters", "Monsters", false);
    private final IntSetting placeDelay = settings().integer("place-delay", "Place delay (ticks)", 0, 10, 0);
    private final IntSetting breakDelay = settings().integer("break-delay", "Break delay (ticks)", 0, 10, 0);
    private final BooleanSetting rotate = settings().bool("rotate", "Rotate", true);

    private int placeTimer;
    private int breakTimer;

    public CrystalAura() {
        super("crystal-aura", "Crystal Aura", "Automatically places and attacks crystals.", MeteorCategory.COMBAT);
        tickEveryTick();
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || self.dead() || world == null || "spectator".equals(self.gameMode())) {
            return;
        }
        EntityView[] targets = targets(game);
        if (targets.length == 0) {
            return;
        }
        if (breakTimer > 0) {
            breakTimer--;
        } else {
            doBreak(game, self, world, targets);
        }
        if (placeTimer > 0) {
            placeTimer--;
        } else {
            doPlace(game, self, world, targets);
        }
    }

    /** Attacks the best crystal in range when the blast clears the damage floors. */
    private void doBreak(MeteorGame game, SelfView self, WorldView world, EntityView[] targets) {
        EntityView selfEntity = selfEntity(game, self);
        for (EntityView crystal :
                EntityUtils.targets(game, breakRange.get(), entity -> CRYSTAL.equals(entity.type()))) {
            if (antiSuicide.get()
                    && selfEntity != null
                    && blastDamage(world, selfEntity, crystal) >= maxSelfDamage.get()) {
                continue;
            }
            double damage = 0;
            for (EntityView target : targets) {
                damage = Math.max(damage, blastDamage(world, target, crystal));
            }
            if (damage < effectiveMinDamage(targets)) {
                continue;
            }
            if (rotate.get()) {
                Rotations.Rotation aim =
                        Rotations.to(self.x(), self.eyeY(), self.z(), crystal.x(), crystal.y(), crystal.z());
                Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_MEDIUM, 1, false);
            }
            if (self.attack(crystal.id())) {
                breakTimer = breakDelay.get();
            }
            return;
        }
    }

    private static double blastDamage(WorldView world, EntityView target, EntityView crystal) {
        return DamageUtils.explosionDamage(
                world, target, crystal.x(), crystal.y(), crystal.z(), DamageUtils.CRYSTAL_POWER);
    }

    /** Places a crystal on the highest-damage free cell around the best target. */
    private void doPlace(MeteorGame game, SelfView self, WorldView world, EntityView[] targets) {
        EntityView target = targets[0];
        EntityView selfEntity = selfEntity(game, self);
        int tx = (int) Math.floor(target.x());
        int ty = (int) Math.floor(target.y());
        int tz = (int) Math.floor(target.z());
        int radius = (int) Math.ceil(placeRange.get());

        double bestDamage = 0;
        int[] bestSupport = null;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dy = -1; dy <= 0; dy++) {
                    int[] cell = {tx + dx, ty + dy, tz + dz};
                    double damage = cellDamage(game, self, world, targets, selfEntity, cell);
                    if (damage > bestDamage) {
                        bestDamage = damage;
                        bestSupport = cell;
                    }
                }
            }
        }
        if (bestSupport == null) {
            return;
        }
        placeCrystal(self, bestSupport[0], bestSupport[1], bestSupport[2]);
        placeTimer = placeDelay.get();
    }

    /** The damage a crystal on top of one support cell would deal, or 0 when it can't go there. */
    private double cellDamage(
            MeteorGame game, SelfView self, WorldView world, EntityView[] targets, EntityView selfEntity, int[] cell) {
        int sx = cell[0];
        int sy = cell[1];
        int sz = cell[2];
        if (sy + 1 >= world.buildHeight() || !world.isLoaded(sx, sz)) {
            return 0;
        }
        double cx = sx + 0.5;
        double cy = sy + 1;
        double cz = sz + 0.5;
        BlockStateView supportBlock = world.block(sx, sy, sz);
        boolean hardSupport =
                "minecraft:obsidian".equals(supportBlock.id()) || "minecraft:bedrock".equals(supportBlock.id());
        if (!hardSupport && (!support.get() || !supportBlock.isReplaceable() || !placeSupport(self, world, cell))) {
            return 0;
        }
        if (!world.block(sx, sy + 1, sz).isReplaceable() || intersectsEntities(game, cx, cy, cz)) {
            return 0;
        }
        if (selfEntity != null
                && DamageUtils.explosionDamage(world, selfEntity, cx, cy, cz, DamageUtils.CRYSTAL_POWER)
                        > maxSelfDamage.get()) {
            return 0;
        }
        double damage = 0;
        for (EntityView target : targets) {
            damage =
                    Math.max(damage, DamageUtils.explosionDamage(world, target, cx, cy, cz, DamageUtils.CRYSTAL_POWER));
        }
        return damage >= effectiveMinDamage(targets) ? damage : 0;
    }

    /** Obsidian support under a crystal cell, clicked against a solid neighbour. */
    private boolean placeSupport(SelfView self, WorldView world, int[] cell) {
        for (int i = 0; i < NEIGHBOURS.length; i++) {
            if (!world.block(cell[0] + NEIGHBOURS[i][0], cell[1] + NEIGHBOURS[i][1], cell[2] + NEIGHBOURS[i][2])
                    .isSolid()) {
                continue;
            }
            if (InvUtils.selectItem(this, self, "minecraft:obsidian") < 0) {
                return false;
            }
            boolean placed = self.useBlock(
                    cell[0] + NEIGHBOURS[i][0],
                    cell[1] + NEIGHBOURS[i][1],
                    cell[2] + NEIGHBOURS[i][2],
                    FACES[i],
                    false);
            InvUtils.restore(this, self);
            return placed;
        }
        return false;
    }

    /** Selects the crystal item and clicks the top face of the support cell. */
    private void placeCrystal(SelfView self, int sx, int sy, int sz) {
        if (InvUtils.selectItem(this, self, CRYSTAL) < 0) {
            return;
        }
        Rotations.Rotation aim = Rotations.to(self.x(), self.eyeY(), self.z(), sx + 0.5, sy + 1.2, sz + 0.5);
        Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_MEDIUM, 1, false);
        self.useBlock(sx, sy, sz, "up", false);
        InvUtils.restore(this, self);
    }

    /** Whether any entity's box overlaps the crystal cell (box-width approximation). */
    private boolean intersectsEntities(MeteorGame game, double cx, double cy, double cz) {
        for (EntityView entity : game.entities()) {
            if (entity.dead()) {
                continue;
            }
            double half = entity.boxWidth() + 0.5;
            if (Math.abs(entity.x() - cx) < half
                    && Math.abs(entity.z() - cz) < half
                    && entity.y() < cy + 2
                    && entity.y() + entity.eyeHeight() * 1.2 > cy) {
                return true;
            }
        }
        return false;
    }

    /** Face place drops the floor when the target is boxed in or nearly dead (health <= 8). */
    private double effectiveMinDamage(EntityView[] targets) {
        if (!facePlace.get()) {
            return minDamage.get();
        }
        MeteorGame game = meteor();
        WorldView world = game == null ? null : game.worldView();
        if (world == null) {
            return minDamage.get();
        }
        EntityView target = targets[0];
        if (target.health() <= 8) {
            return 1.5; // Meteor face-places low-health targets; armor-broken needs P-25
        }
        int fx = (int) Math.floor(target.x());
        int fy = (int) Math.floor(target.y());
        int fz = (int) Math.floor(target.z());
        int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        int walls = 0;
        for (int[] side : sides) {
            BlockStateView wall = world.block(fx + side[0], fy, fz + side[1]);
            if (wall.hardness() >= 50 || wall.hardness() < 0) {
                walls++;
            }
        }
        return walls == sides.length ? 1.5 : minDamage.get();
    }

    private EntityView[] targets(MeteorGame game) {
        return EntityUtils.targets(
                        game,
                        targetRange.get(),
                        entity -> EntityUtils.combatTarget(entity, players.get(), false, monsters.get(), false))
                .toArray(new EntityView[0]);
    }

    private static EntityView selfEntity(MeteorGame game, SelfView self) {
        for (EntityView entity : game.entities()) {
            if (entity.isPlayer() && entity.distanceTo(self.x(), self.y(), self.z()) < 0.6) {
                return entity;
            }
        }
        return null;
    }
}
