package meteorport.features.packetmine;

import incari.framework.event.ClickListener;
import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.ColorSetting;
import incari.framework.setting.IntSetting;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.BlockStateView;
import meteorport.game.HitView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.RenderUtils;
import meteorport.util.Rotations;

/**
 * Packet Mine: mines blocks by sending the destroy packets themselves, no mining animation.
 *
 * <p>Meteor's shape, on the port's events: every left-click on a block adds a target with the
 * face you clicked (the oldest mines first), and the module turns the server's view first, then
 * sends the START and STOP destroy packets for it once the delay has passed (Meteor's
 * {@code ServerboundPlayerActionPacket} pair through the game's prediction sequence). While
 * mining, {@code obscure-breaking-progress} spams the abort packet every tick to hide the
 * server's progress, and {@code auto-switch} tells the server the hotbar slot changed to the
 * fastest tool on the bar — the packet only, the client's own selection stays (Meteor's silent
 * switch) — then resyncs the real slot once the block is ready. The box draws the module's red
 * while the block is worked and its green when the module counts it ready.
 *
 * <p>The progress math is Meteor's: the block's per-tick break delta for the best tool on the
 * hotbar ({@code BlockUtils.getBreakDelta}) times the ticks spent. The tool's speed comes from
 * its id's tier (wood 2, stone 4, iron 6, diamond 8, netherite 9, gold 12) when its family
 * matches the block, bare-hand speed 1 otherwise, over hardness × 30 harvestable or × 100 not.
 * The harvest check approximates Meteor's correct-tool tags with a small per-block tier table:
 * the item's real attribute components are still PATCHES.md P-31.
 */
public final class PacketMine extends MeteorModule {

    /** Where the box draws: Meteor's lines/sides/both shape modes. */
    public enum ShapeMode {
        BOTH("Both"),
        SIDES("Sides"),
        LINES("Lines");

        private final String label;

        ShapeMode(String label) {
            this.label = label;
        }

        /** What the settings screen calls it. */
        public String label() {
            return label;
        }
    }

    private static final String[] SHOVEL_IDS = {
        "minecraft:dirt",
        "minecraft:grass_block",
        "minecraft:sand",
        "minecraft:gravel",
        "minecraft:snow",
        "minecraft:snow_layer",
        "minecraft:soul_sand",
        "minecraft:soul_soil",
        "minecraft:coarse_dirt",
        "minecraft:podzol",
        "minecraft:rooted_dirt",
        "minecraft:mud"
    };

    private final IntSetting delay = settings()
            .integer("delay", "Delay (ticks)", 0, 20, 1)
            .describedAs("Ticks waited before a new target's first destroy packets.");
    private final BooleanSetting rotate =
            settings().bool("rotate", "Rotate", true).describedAs("Turns toward the mined block first.");
    private final BooleanSetting autoSwitch = settings()
            .bool("auto-switch", "Auto switch", false)
            .describedAs("Tells the server the best hotbar tool is selected once the block is ready.");
    private final BooleanSetting notOnUse = settings()
            .bool("not-on-use", "Not on use", true)
            .describedAs("The tool switch waits while you are eating, drawing a bow or blocking.")
            .visibleWhen(autoSwitch::get);
    private final BooleanSetting obscureBreakingProgress = settings()
            .bool("obscure-breaking-progress", "Obscure breaking progress", false)
            .describedAs("Spams the abort packet while mining, so the server shows no break animation.");
    private final BooleanSetting render =
            settings().bool("render", "Render", true).describedAs("Draws the box on the mined block.");
    private final ChoiceSetting<ShapeMode> shapeMode =
            settings().choice("shape-mode", "Shape mode", ShapeMode.values(), ShapeMode.BOTH, ShapeMode::label);
    private final ColorSetting readySideColor =
            settings().add(new ColorSetting("ready-side-color", "Ready side color", 0x00CC000A, true));
    private final ColorSetting readyLineColor =
            settings().add(new ColorSetting("ready-line-color", "Ready line color", 0x00CC00FF, true));
    private final ColorSetting sideColor =
            settings().add(new ColorSetting("side-color", "Side color", 0xCC00000A, true));
    private final ColorSetting lineColor =
            settings().add(new ColorSetting("line-color", "Line color", 0xCC0000FF, true));

    /** One clicked block: position, the face the click met, and the mining state. */
    private static final class Target {

        final int x;
        final int y;
        final int z;
        final String face;
        final String blockId;
        final float hardness;
        int timer;
        boolean mining;
        boolean turned;
        long startedAt;

        Target(int x, int y, int z, String face, String blockId, float hardness, int delay) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.face = face;
            this.blockId = blockId;
            this.hardness = hardness;
            this.timer = delay;
        }

        /** Meteor's progress: the per-tick break delta times the ticks spent mining. */
        double progress(long now, double perTick) {
            if (!mining || hardness < 0) {
                return 0;
            }
            return perTick * ((now - startedAt) + 1);
        }
    }

    private final Deque<Target> targets = new ArrayDeque<>();
    private boolean acquire;
    private boolean swapped;
    private boolean shouldUpdateSlot;
    private long tickCount;

    public PacketMine() {
        super(
                "packetmine",
                "Packet Mine",
                "Sends packets to mine blocks without the animation.",
                MeteorCategory.PACKET);
        tickEveryTick();
        on(Events.WORLD, this::onWorldRender);
        on(Events.CLICK, (ClickListener) button -> {
            if (button == ClickListener.LEFT) {
                acquire = true; // Meteor mines every block you left-click
            }
        });
    }

    @Override
    protected void onEnable() {
        targets.clear();
        swapped = false;
        shouldUpdateSlot = false;
        tickCount = 0;
    }

    @Override
    protected void onDisable() {
        MeteorGame game = meteor();
        // Meteor resyncs the carried item on disable so the server's slot matches the client's.
        if (shouldUpdateSlot && game != null) {
            SelfView self = game.self();
            if (self != null) {
                game.sendCarriedItem(self.selectedSlot());
            }
        }
        targets.clear();
        shouldUpdateSlot = false;
    }

    private void onWorldRender(WorldCanvas canvas) {
        if (!render.get() || targets.isEmpty()) {
            return;
        }
        SelfView self = null;
        MeteorGame game = meteor();
        if (game != null) {
            self = game.self();
        }
        for (Target target : targets) {
            boolean ready = self != null && target.mining && target.progress(tickCount, perTick(self, target)) >= 1;
            boolean sides = shapeMode.get() != ShapeMode.LINES;
            boolean lines = shapeMode.get() != ShapeMode.SIDES;
            int side = sides ? (ready ? readySideColor.get() : sideColor.get()) : 0;
            int line = lines ? (ready ? readyLineColor.get() : lineColor.get()) : 0;
            RenderUtils.box(canvas, target.x, target.y, target.z, target.x + 1, target.y + 1, target.z + 1, side, line);
        }
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        var world = game.worldView();
        if (self == null || self.dead() || world == null) {
            return;
        }
        tickCount++;

        // A click this tick adds its block, Meteor's onStartBreakingBlock: one target per press,
        // no duplicates, oldest mines first. Meteor resets the silent switch per click.
        if (acquire) {
            acquire = false;
            Target clicked = acquireTarget(self, world);
            if (clicked != null && !isMining(clicked.x, clicked.y, clicked.z)) {
                targets.addLast(clicked);
                swapped = false;
                shouldUpdateSlot = false;
            }
        }

        removeStale(self, world);

        if (shouldUpdateSlot) {
            // The server's slot is the silent switch's; put the client's own slot back.
            game.sendCarriedItem(self.selectedSlot());
            shouldUpdateSlot = false;
            swapped = false;
        }

        if (!targets.isEmpty()) {
            Target first = targets.getFirst();
            double perTick = perTick(self, first);
            mine(game, self, first);

            if (first.progress(tickCount, perTick) >= 1
                    && !swapped
                    && autoSwitch.get()
                    && (!self.usingItem() || !notOnUse.get())) {
                int slot = fastestTool(self, first.blockId);
                if (slot >= 0 && slot != self.selectedSlot()) {
                    game.sendCarriedItem(slot);
                    swapped = true;
                    shouldUpdateSlot = true;
                }
            }
        }
    }

    /** Whether a block this position is already among the targets. */
    private boolean isMining(int x, int y, int z) {
        for (Target target : targets) {
            if (target.x == x && target.y == y && target.z == z) {
                return true;
            }
        }
        return false;
    }

    /** Meteor's shouldRemove: the block broke, or it timed out, or it left reach. */
    private void removeStale(SelfView self, WorldView world) {
        Iterator<Target> it = targets.iterator();
        while (it.hasNext()) {
            Target target = it.next();
            BlockStateView state = world.block(target.x, target.y, target.z);
            boolean broken = state.isAir() || !state.id().equals(target.blockId);
            boolean timeout = target.mining
                    && target.progress(tickCount, perTick(self, target)) > 2
                    && tickCount - target.startedAt > 50;
            // Meteor measures eye-to-face-point reach; the port's range read is the raycast, so
            // the face point stands in: 6 blocks is past the game's interaction range. eyeY() is
            // an absolute Y (the adapter returns getEyeY()), so it stands alone here.
            double dx = self.x() - (target.x + 0.5);
            double dy = self.eyeY() - (target.y + 0.5);
            double dz = self.z() - (target.z + 0.5);
            boolean distance = dx * dx + dy * dy + dz * dz > 36.0;
            if (broken || timeout || distance) {
                it.remove();
            }
        }
    }

    /** Meteor's mine(): turn first, wait out the delay, send the destroy pair once, abort spam. */
    private void mine(MeteorGame game, SelfView self, Target target) {
        if (rotate.get() && !target.turned) {
            // Meteor sends the destroy pair from the rotation-complete callback; the port's
            // queue rides the next movement packet, so the pair goes out the tick after.
            Rotations.Rotation aim =
                    Rotations.to(self.x(), self.eyeY(), self.z(), target.x + 0.5, target.y + 0.5, target.z + 0.5);
            Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_HIGH, 2, false);
            target.turned = true;
            return;
        }
        if (target.timer <= 0) {
            if (!target.mining) {
                game.sendPlayerAction("start", target.x, target.y, target.z, target.face);
                game.sendPlayerAction("stop", target.x, target.y, target.z, target.face);
                target.mining = true;
                target.startedAt = tickCount;
            }
        } else {
            target.timer--;
        }
        if (target.mining && obscureBreakingProgress.get()) {
            game.sendPlayerAction("abort", target.x, target.y, target.z, target.face);
        }
    }

    /**
     * The block's per-tick break delta for the best tool on the hotbar, Meteor's
     * {@code BlockUtils.getBreakDelta(bestToolSlot, state)}: the tool's speed over hardness × 30
     * when the block drops (or needs no tool), hardness × 100 when it doesn't.
     */
    private double perTick(SelfView self, Target target) {
        if (target.hardness < 0) {
            return 0; // unbreakable (bedrock, end portal frame)
        }
        if (target.hardness == 0) {
            return 1; // instant mine
        }
        String family = blockFamily(target.blockId);
        int slot = fastestTool(self, target.blockId);
        double speed = 1;
        boolean canHarvest = !"pickaxe".equals(family);
        if (slot >= 0) {
            String toolId = self.slot(slot).itemId();
            speed = toolSpeed(toolId);
            canHarvest = canHarvest(family, target.blockId, toolId);
        }
        double divisor = target.hardness * (canHarvest ? 30.0 : 100.0);
        return speed / divisor;
    }

    /** The hotbar slot of the fastest tool family for the block, or -1 to keep the held item. */
    private int fastestTool(SelfView self, String blockId) {
        String family = blockFamily(blockId);
        if (family.isEmpty()) {
            return -1; // hoe or hand blocks: no family to pick
        }
        int best = -1;
        double bestSpeed = 0;
        for (int i = 0; i < 9; i++) {
            String id = self.slot(i).itemId();
            if (id.endsWith("_" + family) || (family.equals("shovel") && id.endsWith("_spade"))) {
                double speed = toolSpeed(id);
                if (speed > bestSpeed) {
                    bestSpeed = speed;
                    best = i;
                }
            }
        }
        return best;
    }

    /**
     * Which tool family the block wants, by id: Meteor reads the block's own tool tag
     * (needs the vendor tree), so the id stands in — the same families the mineable tags cover.
     */
    private static String blockFamily(String blockId) {
        if (isShovelly(blockId)) {
            return "shovel";
        }
        if (blockId.endsWith("_log")
                || blockId.endsWith("_planks")
                || blockId.endsWith("_wood")
                || blockId.endsWith("_stem")
                || blockId.endsWith("_hyphae")
                || blockId.contains("fence")
                || blockId.contains("door")
                || blockId.contains("sign")
                || blockId.contains("chest")) {
            return "axe";
        }
        if (blockId.endsWith("_ore")
                || blockId.contains("deepslate")
                || blockId.contains("stone")
                || blockId.contains("cobblestone")
                || blockId.contains("obsidian")
                || blockId.contains("metal")
                || blockId.contains("mineral")
                || blockId.contains("quartz")
                || blockId.contains("brick")
                || blockId.contains("concrete")
                || blockId.contains("iron")
                || blockId.contains("anvil")
                || blockId.contains("rail")) {
            return "pickaxe";
        }
        if (blockId.contains("leaves")
                || blockId.contains("sponge")
                || blockId.contains("hay")
                || blockId.contains("target")
                || blockId.contains("shroomlight")
                || blockId.contains("netherrack")
                || blockId.contains("dripstone")) {
            return "hoe";
        }
        return "";
    }

    /** The item id's tier speed: Meteor reads it from the item's attributes (P-31 stands in). */
    private static double toolSpeed(String itemId) {
        if (itemId.contains("_netherite_")) {
            return 9;
        }
        if (itemId.contains("_diamond_")) {
            return 8;
        }
        if (itemId.contains("_iron_")) {
            return 6;
        }
        if (itemId.contains("_stone_")) {
            return 4;
        }
        if (itemId.contains("_golden_") || itemId.contains("_gold_")) {
            return 12;
        }
        if (itemId.contains("_wooden_") || itemId.contains("_wood_")) {
            return 2;
        }
        return 1;
    }

    /**
     * Whether the block drops with the held tool: an approximation of Meteor's
     * requires-correct-tool tags, by the block's lowest harvest tier (wood 0, stone 1, iron 2,
     * diamond 3, netherite 4).
     */
    private static boolean canHarvest(String family, String blockId, String itemId) {
        if (!"pickaxe".equals(family)) {
            return true; // shovel, axe and hoe blocks drop bare-handed
        }
        double tier = tierOf(itemId);
        return tier >= minTier(blockId);
    }

    /** The tool id's harvest tier, the same scale as {@link #minTier}. */
    private static double tierOf(String itemId) {
        if (itemId.contains("_netherite_")) {
            return 4;
        }
        if (itemId.contains("_diamond_")) {
            return 3;
        }
        if (itemId.contains("_iron_")) {
            return 2;
        }
        if (itemId.contains("_stone_")) {
            return 1;
        }
        return 0; // wooden, golden and bare hand
    }

    /** The block's lowest harvest tier, the vanilla requires-correct-tool shortlist. */
    private static double minTier(String blockId) {
        if (blockId.contains("ancient_debris")) {
            return 4;
        }
        if (blockId.contains("obsidian")) {
            return 3;
        }
        if (blockId.contains("emerald_ore")
                || blockId.contains("diamond_ore")
                || blockId.contains("gold_ore")
                || blockId.contains("redstone_ore")
                || blockId.contains("deepslate")) {
            return 2;
        }
        if (blockId.contains("iron_ore")
                || blockId.contains("copper_ore")
                || blockId.contains("lapis_ore")
                || blockId.contains("coal_ore")) {
            return 1;
        }
        return 0;
    }

    private static boolean isShovelly(String id) {
        for (String wanted : SHOVEL_IDS) {
            if (id.equals(wanted)) {
                return true;
            }
        }
        return false;
    }

    /** The click's target, or nothing: a block in reach with the face the ray met. */
    private Target acquireTarget(SelfView self, WorldView world) {
        HitView hit = self.raycast(5.5);
        if (!"block".equals(hit.kind()) || hit.face().isEmpty()) {
            return null;
        }
        BlockStateView state = world.block(hit.blockX(), hit.blockY(), hit.blockZ());
        if (state.isAir()) {
            return null;
        }
        return new Target(
                hit.blockX(), hit.blockY(), hit.blockZ(), hit.face(), state.id(), state.hardness(), delay.get());
    }
}
