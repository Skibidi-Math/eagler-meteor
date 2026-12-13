package meteorport.features.autotool;

import incari.framework.event.BlockBreak;
import incari.framework.event.Events;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.SlotView;

/**
 * AutoTool: automatically switches to the most effective tool when performing an action.
 *
 * <p>While you mine, the port reads the block under the break and picks the hotbar slot whose tool
 * family fits it (pickaxe, shovel, axe, hoe or shears), scored by material, the efficiency
 * enchantment and the anti-break durability floor, then selects it. With switch-back the old slot
 * comes back a few ticks after the last break. Breaking with a tool under the durability floor is
 * cancelled while anti-break is on.
 *
 * <p>Known gaps against Meteor 1:1 (docs/meteor/PATCHES.md): the port can't ask the game how fast
 * an item mines a block (P-31 item data), so the fit is a block-family and material heuristic, a
 * close but not exact match to Meteor's destroy-speed scoring; and the switch fires from the
 * block-break event rather than Meteor's start-breaking hook (P-41), so the first ticks of a break
 * may still run on the old tool.
 */
public final class AutoTool extends MeteorModule {

    /** The tool family a block asks for, by its id's words, checked in order. */
    private static final String[][] FAMILIES = {
        {
            "pickaxe",
            "ore",
            "deepslate",
            "stone",
            "obsidian",
            "netherrack",
            "basalt",
            "blackstone",
            "iron",
            "copper",
            "gold",
            "diamond",
            "emerald",
            "lapis",
            "redstone",
            "quartz",
            "concrete"
        },
        {"shovel", "dirt", "sand", "gravel", "clay", "snow", "mud", "soul", "podzol", "moss", "farmland"},
        {"axe", "log", "wood", "planks", "stem", "hyphae", "bamboo", "crafting_table", "fence", "chest"},
        {"shears", "leaves", "wool", "cobweb"},
        {"hoe", "crop", "wheat", "carrots", "potatoes", "beetroots", "sculk", "sugar_cane", "vine"}
    };

    private final BooleanSetting antiBreak =
            settings().bool("anti-break", "Anti break", false).describedAs("Stops you from breaking your tool.");
    private final IntSetting breakDurability = settings()
            .integer("anti-break-percentage", "Anti break %", 1, 100, 10)
            .describedAs("The durability percentage to stop using a tool at.");
    private final BooleanSetting switchBack = settings().bool("switch-back", "Switch back", false);
    private final IntSetting switchDelay = settings().integer("switch-delay", "Switch delay (ticks)", 0, 10, 0);

    private int previousSlot = -1;
    private int pendingSlot = -1;
    private int pendingTicks;
    private int idleTicks;

    public AutoTool() {
        super("autotool", "Auto Tool", "Automatically switches to the most effective tool.", MeteorCategory.PLAYER);
        tickEveryTick();
        on(Events.BLOCK_BREAK, this::onBlockBreak);
    }

    @Override
    protected void onEnable() {
        previousSlot = -1;
        pendingSlot = -1;
        idleTicks = 0;
    }

    @Override
    protected void onDisable() {
        restore();
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead()) {
            return;
        }

        if (pendingSlot >= 0 && pendingTicks-- <= 0) {
            select(self, pendingSlot);
            pendingSlot = -1;
        }
        if (switchBack.get() && previousSlot >= 0 && ++idleTicks > 10) {
            restore();
        }
    }

    private void onBlockBreak(BlockBreak block) {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead() || "creative".equals(self.gameMode())) {
            return;
        }
        idleTicks = 0;

        // Meteor's silk-touch-for-ender-chest guard: breaking one with a non-silk tool
        // drops nothing, so AutoTool stands aside unless you already hold the right pick.
        if (block.blockName().equals("minecraft:ender_chest")) {
            return;
        }

        String family = family(block.blockName());
        if (family == null) {
            return;
        }
        int current = self.selectedSlot();
        int bestScore = score(self.slot(current), family);
        int found = -1;
        for (int i = 0; i < 9; i++) {
            SlotView stack = self.slot(i);
            if (stack.empty() || unusable(stack)) {
                continue;
            }
            int slotScore = score(stack, family);
            if (slotScore > bestScore) {
                bestScore = slotScore;
                found = i;
            }
        }

        if (found != -1 && found != current) {
            if (switchDelay.get() == 0) {
                select(self, found);
            } else {
                pendingSlot = found;
                pendingTicks = switchDelay.get();
            }
        }
        if (antiBreak.get()
                && unusable(self.slot(current))
                && !self.slot(current).empty()) {
            block.cancel();
        }
    }

    private void select(SelfView self, int slot) {
        if (previousSlot == -1) {
            previousSlot = self.selectedSlot();
        }
        self.setSelectedSlot(slot);
    }

    private void restore() {
        MeteorGame game = meteor();
        if (game != null && game.self() != null && previousSlot >= 0) {
            game.self().setSelectedSlot(previousSlot);
        }
        previousSlot = -1;
    }

    /** Whether the tool is at or under the anti-break floor. */
    private boolean unusable(SlotView stack) {
        if (!antiBreak.get() || stack.empty() || stack.maxDurability() == 0) {
            return false;
        }
        return stack.durabilityLeft() <= stack.maxDurability() * breakDurability.get() / 100;
    }

    /** Material, efficiency and durability floor, for slots of the right family. */
    private int score(SlotView stack, String family) {
        if (stack.empty()) {
            return -1;
        }
        String id = stack.itemId();
        boolean fits = "shears".equals(family)
                ? id.equals("minecraft:shears") || id.endsWith("_hoe")
                : id.endsWith("_" + family);
        if (!fits || unusable(stack)) {
            return -1;
        }
        // Destroy-speed order, Meteor's scoring truth: gold mines fastest, then
        // netherite, diamond, iron, stone. (Wood is the 0 floor.)
        int material = id.equals("minecraft:shears")
                ? 6000
                : id.startsWith("minecraft:golden")
                        ? 5000
                        : id.startsWith("minecraft:netherite")
                                ? 4000
                                : id.startsWith("minecraft:diamond")
                                        ? 3000
                                        : id.startsWith("minecraft:iron")
                                                ? 2000
                                                : id.startsWith("minecraft:stone") ? 1000 : 0;
        return material + enchantLevel(stack.enchantments(), "minecraft:efficiency");
    }

    private String family(String blockName) {
        for (String[] family : FAMILIES) {
            for (int i = 1; i < family.length; i++) {
                if (blockName.contains(family[i])) {
                    return family[0];
                }
            }
        }
        return null;
    }

    /** Reads a level out of the slot's enchantment list ("minecraft:efficiency=4,..."). */
    @SuppressWarnings("StringSplitter")
    private int enchantLevel(String enchantments, String id) {
        for (String entry : enchantments.split(",")) {
            int split = entry.indexOf('=');
            if (split > 0 && entry.substring(0, split).trim().equals(id)) {
                try {
                    return Integer.parseInt(entry.substring(split + 1).trim());
                } catch (NumberFormatException e) {
                    return 0;
                }
            }
        }
        return 0;
    }
}
