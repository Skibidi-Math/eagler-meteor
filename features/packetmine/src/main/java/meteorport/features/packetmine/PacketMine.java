package meteorport.features.packetmine;

import incari.framework.event.ClickListener;
import incari.framework.event.Events;
import incari.framework.hud.WorldCanvas;
import incari.framework.setting.BooleanSetting;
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
 * face you clicked (the oldest mines first), and the module sends the START and STOP destroy
 * packets for it once the delay has passed (Meteor's {@code ServerboundPlayerActionPacket} pair,
 * the game's own packet). While mining, {@code obscure-breaking-progress} spams the abort packet
 * every tick to hide the server's progress, and {@code auto-switch} tells the server the hotbar
 * slot changed to the best tool family on the bar — the packet only, the client's own selection
 * stays (Meteor's silent switch) — then resyncs the real slot once the block is ready. The box
 * draws red while the block is worked and green when the module counts it ready.
 *
 * <p>Known gaps against Meteor 1:1: the break-speed math. Meteor's progress is the real break
 * delta of the best tool times the ticks spent ({@code BlockUtils.getBreakDelta}); the port
 * reads only the block's hardness (the item's destroy-speed attributes are PATCHES.md, P-31's
 * data-component read), so readiness is counted at bare-hand speed and blocks slower than that
 * stay "working" longer than Meteor would say. The click also can't cancel the game's own
 * mining the way Meteor's StartBreakingBlockEvent does; the game may swing at the block while
 * the packets work.
 */
public final class PacketMine extends MeteorModule {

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
        double progress(long now) {
            if (!mining) {
                return 0;
            }
            if (hardness < 0) {
                return 0;
            }
            // Bare-hand speed (the item's speed attributes need P-31): one unit per tick over
            // the game's 30 divisor for a harvestable block.
            double perTick = hardness <= 0 ? 1.0 : 1.0 / (hardness * 30.0);
            return perTick * ((now - startedAt) + 1);
        }
    }

    private final Deque<Target> targets = new ArrayDeque<>();
    private boolean acquire;
    private boolean swapped;
    private boolean shouldUpdateSlot;
    private long tickCount;

    public PacketMine() {
        super("packetmine", "Packet Mine", "Sends packets to mine blocks without the animation.", MeteorCategory.WORLD);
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
        for (Target target : targets) {
            boolean ready = target.progress(tickCount) >= 1;
            int side = ready ? RenderUtils.withAlpha(0x00CC00, 30) : RenderUtils.withAlpha(0xCC0000, 30);
            int line = ready ? RenderUtils.withAlpha(0x00CC00, 255) : RenderUtils.withAlpha(0xCC0000, 255);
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
        // no duplicates, oldest mines first.
        if (acquire) {
            acquire = false;
            Target clicked = acquireTarget(self, world);
            if (clicked != null && !isMining(clicked.x, clicked.y, clicked.z)) {
                targets.addLast(clicked);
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
            mine(game, self, first);

            if (first.progress(tickCount) >= 1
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
            boolean timeout = target.progress(tickCount) > 2 && tickCount - target.startedAt > 50;
            // Meteor measures eye-to-face-point reach; the port's range read is the raycast, so
            // the face point stands in: 6 blocks is past the game's interaction range.
            double dx = self.x() - (target.x + 0.5);
            double dy = (self.y() + self.eyeY()) - (target.y + 0.5);
            double dz = self.z() - (target.z + 0.5);
            boolean distance = dx * dx + dy * dy + dz * dz > 36.0;
            if (broken || timeout || distance) {
                it.remove();
            }
        }
    }

    /** Meteor's mine(): turn, wait out the delay, send the destroy pair once, then abort spam. */
    private void mine(MeteorGame game, SelfView self, Target target) {
        if (rotate.get()) {
            Rotations.Rotation aim =
                    Rotations.to(self.x(), self.eyeY(), self.z(), target.x + 0.5, target.y + 0.5, target.z + 0.5);
            Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_HIGH, 2, false);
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

    /** The hotbar slot of the best tool family for the block, or -1 to keep the held item. */
    private int fastestTool(SelfView self, String blockId) {
        String suffix;
        if (isShovelly(blockId)) {
            suffix = "_shovel";
        } else if (blockId.endsWith("_log")
                || blockId.endsWith("_planks")
                || blockId.endsWith("_wood")
                || blockId.endsWith("_stem")
                || blockId.endsWith("_hyphae")
                || blockId.contains("fence")
                || blockId.contains("door")
                || blockId.contains("sign")
                || blockId.contains("chest")) {
            suffix = "_axe";
        } else if (blockId.endsWith("_ore")
                || blockId.contains("deepslate")
                || blockId.contains("stone")
                || blockId.contains("cobblestone")
                || blockId.contains("obsidian")
                || blockId.contains("metal")
                || blockId.contains("mineral")
                || blockId.contains("quartz")
                || blockId.contains("brick")
                || blockId.contains("concrete")) {
            suffix = "_pickaxe";
        } else {
            return -1; // hoe or hand blocks: no family to pick
        }
        int best = -1;
        for (int i = 0; i < 9; i++) {
            String id = self.slot(i).itemId();
            if (id.endsWith(suffix)) {
                best = i;
                break;
            }
        }
        return best;
    }

    private boolean isShovelly(String id) {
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
