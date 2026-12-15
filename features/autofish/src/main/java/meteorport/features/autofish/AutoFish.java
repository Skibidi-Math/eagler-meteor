package meteorport.features.autofish;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.game.SlotView;
import meteorport.util.Utils;

/**
 * AutoFish: automatically fishes for you.
 *
 * <p>The port runs Meteor's state machine as far as the facade reaches: it picks the best usable
 * rod (enchantments scored, unusable rods skipped), casts it with a use, then watches the bobber
 * for the bite - the server yanks the bobber's motion when a fish takes the hook, and that pull
 * is visible on the bobber entity - and reels in the moment it sees one, recasting after the cast
 * delay, with the variance settings jittering both delays. A bobber that goes missing while
 * fishing (reeled by hand, landed) ends the wait too.
 *
 * <p>Known gaps against Meteor 1:1 (docs/meteor/PATCHES.md, P-39 fishing hook state): the bobber's
 * own FishHookState isn't on the facade, so the bite is read from its motion rather than the
 * state enum - a nibble the server pulls harder than usual is still caught, but state-only signals
 * (in-ground bobbers) are not. The facade's use action has no hand parameter, so only a main-hand
 * rod casts (an offhand rod is ignored).
 */
public final class AutoFish extends MeteorModule {

    private static final String ROD = "minecraft:fishing_rod";

    private final BooleanSetting autoSwitch =
            settings().bool("auto-switch", "Auto switch", true).describedAs("Automatically switch to a fishing rod.");
    private final BooleanSetting antiBreak = settings()
            .bool("anti-break", "Anti break", true)
            .describedAs("Avoid using rods that would break if they were cast.");
    private final BooleanSetting autoCast = settings().bool("auto-cast", "Auto cast", true);
    private final IntSetting castDelay = settings()
            .integer("cast-delay", "Cast delay", 1, 60, 14)
            .describedAs("How long to wait between recasts, in ticks.");
    private final IntSetting castDelayVariance =
            settings().integer("cast-delay-variance", "Cast delay variance", 0, 30, 0);

    private enum State {
        Idle,
        Fishing
    }

    /** A bite yanks the bobber down; a quiet bobber drifts under 0.05 a tick. */
    private static final double BITE_PULL = 0.15;
    /** Ticks a Fishing state tolerates no visible bobber before it recasts. */
    private static final int MISSING_BOBBER_TICKS = 10;

    private State state = State.Idle;
    private int bobberMissing;
    private int recastIn;

    public AutoFish() {
        super("autofish", "Auto Fish", "Automatically fishes for you.", MeteorCategory.PLAYER);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        state = State.Idle;
        bobberMissing = 0;
        recastIn = 0;
    }

    @Override
    protected void onDisable() {
        state = State.Idle;
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead() || !self.openScreen().isEmpty()) {
            return;
        }

        int rod = findRod(self);
        if (rod == -1) {
            state = State.Idle;
            return;
        }
        if (rod != self.selectedSlot()) {
            if (!autoSwitch.get()) {
                state = State.Idle;
                return;
            }
            self.setSelectedSlot(rod);
        }

        switch (state) {
            case Idle -> {
                if (recastIn > 0) {
                    recastIn--;
                    return;
                }
                if (autoCast.get() && self.useItem()) {
                    state = State.Fishing;
                    bobberMissing = 0;
                }
            }
            case Fishing -> {
                EntityView bobber = bobber(game, self);
                if (bobber == null) {
                    // The bobber landed out of sight or was reeled by hand: stop waiting.
                    if (++bobberMissing >= MISSING_BOBBER_TICKS) {
                        state = State.Idle;
                        recastIn = jitter(castDelay.get(), castDelayVariance.get());
                    }
                    return;
                }
                bobberMissing = 0;
                if (bobber.velY() < -BITE_PULL
                        || Math.abs(bobber.velX()) > BITE_PULL
                        || Math.abs(bobber.velZ()) > BITE_PULL) {
                    self.useItem(); // the bite: reel in
                    self.swingHand(false);
                    state = State.Idle;
                    recastIn = jitter(castDelay.get(), castDelayVariance.get());
                }
            }
        }
    }

    /** The fishing bobber nearest the player, or null when none is out. */
    private EntityView bobber(MeteorGame game, SelfView self) {
        EntityView best = null;
        double bestDistance = 6 * 6;
        for (EntityView entity : game.entities()) {
            if (!"minecraft:fishing_bobber".equals(entity.type())) {
                continue;
            }
            double d = entity.distanceTo(self.x(), self.y(), self.z());
            if (d <= bestDistance) {
                bestDistance = d;
                best = entity;
            }
        }
        return best;
    }

    /** The best usable rod: selected slot first, then the main-hand hotbar. The offhand
     *  can't cast through the facade's use action, so it isn't considered. */
    private int findRod(SelfView self) {
        int best = -1;
        int bestScore = -1;
        for (int i = 0; i < 9; i++) {
            int score = rodScore(self.slot(i));
            if (score >= 0 && (i == self.selectedSlot() || score > bestScore)) {
                best = i;
                bestScore = i == self.selectedSlot() ? Integer.MAX_VALUE : score;
            }
        }
        return best;
    }

    /** -1 when the slot isn't a usable rod, otherwise its enchantment score. */
    private int rodScore(SlotView stack) {
        if (stack.empty() || !stack.itemId().equals(ROD)) {
            return -1;
        }
        if (antiBreak.get() && stack.maxDurability() > 0 && stack.durabilityLeft() <= 1) {
            return -1;
        }
        return enchantLevel(stack.enchantments(), "minecraft:luck_of_the_sea")
                + enchantLevel(stack.enchantments(), "minecraft:lure")
                + enchantLevel(stack.enchantments(), "minecraft:mending")
                + enchantLevel(stack.enchantments(), "minecraft:unbreaking");
    }

    /** Reads a level out of the slot's enchantment list ("minecraft:lure=2,..."). */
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

    /** The delay plus random jitter, at least one tick. */
    private int jitter(int delay, int variance) {
        return Math.max(1, delay + (variance > 0 ? Utils.randomInt(-variance, variance) : 0));
    }
}
