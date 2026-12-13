package meteorport.features.quiver;

import incari.framework.game.PlayerView;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.FloatSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.Rotations;

/**
 * Quiver: shoots your own tipped arrows at yourself, straight down, for the effects - Meteor's
 * self-buffing bow.
 *
 * <p>On enable it checks the safety gates (usable bow, open head, health, on ground, in a hole),
 * pulls the bow into your hand from wherever it sits when silent bow is on, and collects the
 * tipped arrows in your inventory. Each cycle it swaps the next arrow next to the bow, draws the
 * bow just past the 0.12 power point, queues a rotation straight down, releases, and puts the
 * arrow back, waiting the cooldown between shots. When every collected arrow has been shot it
 * toggles off and puts your original slot back.
 *
 * <p>Known gaps: the facade has no use-item state, so the draw is paced by the module's own tick
 * count and the release is the tick the module stops pressing (hook P-28, Meteor reads
 * `getTicksUsingItem` and calls `releaseUsingItem`); and tipped arrows cannot be filtered by
 * potion contents (hook P-31's data-component access), so every tipped arrow counts and
 * check-effects compares the localized effect names on your own player.
 */
public final class Quiver extends MeteorModule {

    private enum Effect {
        Strength,
        Speed,
        FireResistance,
        Regeneration,
        InstantHealth,
        JumpBoost
    }

    // Meteor moves only arrows tipped with the chosen effect; the facade can't read the tip
    // (P-31, item data components), so any tipped arrow counts and plain/spectral stay put.
    private static final String ARROW_ID = "minecraft:tipped_arrow";
    private final ChoiceSetting<Effect> effect = settings()
            .choice("effect", "Effect", Effect.values(), Effect.Strength, value -> switch (value) {
                case Strength -> "Strength";
                case Speed -> "Speed";
                case FireResistance -> "Fire resistance";
                case Regeneration -> "Regeneration";
                case InstantHealth -> "Instant health";
                case JumpBoost -> "Jump boost";
            })
            .describedAs("Meteor's effect list, as one choice.");
    private final IntSetting cooldown = settings().integer("cooldown", "Cooldown (ticks)", 0, 40, 10);
    private final BooleanSetting checkEffects = settings().bool("check-effects", "Check effects", true);
    private final BooleanSetting silentBow = settings().bool("silent-bow", "Silent bow", true);
    private final BooleanSetting chatInfo = settings().bool("chat-info", "Chat info", false);
    private final BooleanSetting onlyInHoles = settings().bool("only-in-holes", "Only in holes", true);
    private final BooleanSetting onlyOnGround = settings().bool("only-on-ground", "Only on ground", true);
    private final FloatSetting minHealth = settings().decimal("min-health", "Min health", 0, 36, 0.5f, 10);

    private final int[] arrows = new int[8];
    private int arrowCount;
    private int prevSlot = -1;
    private int bowSlot = -1;
    private boolean drawing;
    private int drawTicks;
    private int timer;

    public Quiver() {
        super("quiver", "Quiver", "Shoots arrows at yourself.", MeteorCategory.COMBAT);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        MeteorGame game = meteor();
        if (game == null || game.self() == null) {
            return;
        }
        SelfView self = game.self();
        if (!shouldQuiver(game, self, true)) {
            return;
        }

        prevSlot = self.selectedSlot();
        drawing = false;
        timer = 0;

        arrowCount = 0;
        for (int i = 0; i < 36 && arrowCount < arrows.length; i++) {
            if (i == prevSlot || !isArrow(self.slot(i).itemId())) {
                continue;
            }
            arrows[arrowCount++] = i;
        }
        if (checkEffects.get() && hasEffect(game, effect.get())) {
            arrowCount = 0;
        }
        if (arrowCount == 0) {
            if (chatInfo.get()) {
                error(
                        arrowCount == 0 && hasEffect(game, effect.get())
                                ? "Already have the effect, disabling."
                                : "No tipped arrows found, disabling.");
            }
            toggle();
        }
    }

    @Override
    protected void onDisable() {
        MeteorGame game = meteor();
        if (game != null && game.self() != null && bowSlot >= 0) {
            game.self().swapSlots(game.self().selectedSlot(), prevSlot);
        }
        bowSlot = -1;
        prevSlot = -1;
        drawing = false;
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
        if (!shouldQuiver(game, self, false)) {
            return;
        }
        if (arrowCount == 0) {
            toggle();
            return;
        }
        if (timer > 0) {
            timer--;
            return;
        }

        if (!drawing) {
            int slot = arrows[0];
            self.swapSlots(slot, 9);
            arrows[0] = 9;
            self.useItem();
            drawing = true;
            drawTicks = 0;
        } else {
            drawTicks++;
            self.useItem();
            if (powerForTicks(drawTicks) >= 0.12f) {
                // Straight down, the way Meteor sends the rotation packet for the shot.
                Rotations.queue(self.yaw(), -90.0f, Rotations.PRIORITY_HIGH, 2, false);
                drawing = false;
                int slot = arrows[0];
                self.swapSlots(9, slot);
                shiftArrows();
                timer = cooldown.get();
            }
        }
    }

    /** The bow's charge curve, vanilla's getPowerForTime; 0.12 power lands at two ticks. */
    private static float powerForTicks(int ticks) {
        float f = ticks / 20.0f;
        f = (f * f + f * 2.0f) / 3.0f;
        return f > 1.0f ? 1.0f : f;
    }

    private boolean shouldQuiver(MeteorGame game, SelfView self, boolean first) {
        bowSlot = -1;
        for (int i = 0; i < 41; i++) {
            if ((i >= 36 && i < 40) || !self.slot(i).itemId().equals("minecraft:bow")) {
                continue;
            }
            bowSlot = i;
            break;
        }
        if (bowSlot < 0 || (bowSlot >= 9 && !silentBow.get())) {
            if (chatInfo.get()) {
                error("Couldn't find a usable bow, disabling.");
            }
            toggle();
            return false;
        }
        if (!first && bowSlot != self.selectedSlot()) {
            self.swapSlots(self.selectedSlot(), bowSlot);
        }
        if (!headIsOpen(game, self)) {
            if (chatInfo.get()) {
                error("Not enough space to quiver, disabling.");
            }
            toggle();
            return false;
        }
        if (self.health() + self.absorption() < minHealth.get()) {
            if (chatInfo.get()) {
                error("Not enough health to quiver, disabling.");
            }
            toggle();
            return false;
        }
        if (onlyOnGround.get() && !self.onGround()) {
            if (chatInfo.get()) {
                error("You are not on the ground, disabling.");
            }
            toggle();
            return false;
        }
        if (onlyInHoles.get() && !inHole(game, self)) {
            if (chatInfo.get()) {
                error("You are not in a hole, disabling.");
            }
            toggle();
            return false;
        }
        return true;
    }

    private void shiftArrows() {
        for (int i = 1; i < arrowCount; i++) {
            arrows[i - 1] = arrows[i];
        }
        arrowCount--;
    }

    private boolean headIsOpen(MeteorGame game, SelfView self) {
        WorldView world = game.worldView();
        if (world == null) {
            return false;
        }
        int x = (int) Math.floor(self.x());
        int y = (int) Math.floor(self.y());
        int z = (int) Math.floor(self.z());
        return !world.block(x, y + 1, z).isSolid() && !world.block(x, y + 2, z).isSolid();
    }

    private boolean hasEffect(MeteorGame game, Effect wanted) {
        PlayerView player = game.player();
        if (player == null) {
            return false;
        }
        String needle =
                switch (wanted) {
                    case Strength -> "strength";
                    case Speed -> "speed";
                    case FireResistance -> "fire resistance";
                    case Regeneration -> "regeneration";
                    case InstantHealth -> "instant health";
                    case JumpBoost -> "jump";
                };
        for (int i = 0; i < player.effectCount(); i++) {
            if (player.effect(i).name().toLowerCase(java.util.Locale.ROOT).contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private boolean inHole(MeteorGame game, SelfView self) {
        WorldView world = game.worldView();
        if (world == null) {
            return false;
        }
        int x = (int) Math.floor(self.x());
        int y = (int) Math.floor(self.y());
        int z = (int) Math.floor(self.z());
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] dir : dirs) {
            String id = world.block(x + dir[0], y, z + dir[1]).id();
            if (!(id.equals("minecraft:obsidian")
                    || id.equals("minecraft:crying_obsidian")
                    || id.equals("minecraft:netherite_block")
                    || id.equals("minecraft:respawn_anchor")
                    || id.equals("minecraft:bedrock"))) {
                return false;
            }
        }
        return true;
    }

    private static boolean isArrow(String itemId) {
        return ARROW_ID.equals(itemId);
    }
}
