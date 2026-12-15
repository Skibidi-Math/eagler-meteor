package meteorport.features.killaura;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.FloatSetting;
import incari.framework.setting.IntSetting;
import java.util.List;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.EntityUtils;
import meteorport.util.InvUtils;
import meteorport.util.Rotations;
import meteorport.util.Utils;

/**
 * Kill Aura: attacks the entities around you, Meteor's flagship combat module.
 *
 * <p>The port picks a target the way Meteor's Targeting group does (group toggles instead of the
 * entity-type list, nearest/lowest-health priority), turns toward it through the rotations
 * manager, and swings when the attack cooldown is charged. Auto-switch picks the weapon family
 * from the hotbar and swaps back when {@code swapBack} is on.
 *
 * <p>Known gaps against Meteor 1:1: the entity-type whitelist becomes group toggles, Timing's
 * Smart mode is not ported yet (the cooldown drives attacks), and the shield-mode behaviours need
 * the pre-attack hook (docs/meteor/PATCHES.md, P-08).
 */
public final class KillAura extends MeteorModule {

    private enum RotationMode {
        /** Don't turn; swing from wherever the player looks. */
        None,
        /** Turn toward the target through the movement packets each tick, Meteor's Always. */
        Always
    }

    private enum SortPriority {
        /** Hit whatever is closest. */
        Closest,
        /** Hit whatever has the least health. */
        LowestHealth
    }

    private enum WeaponFamily {
        /** Any sword, best material first. */
        Sword,
        /** Any axe, best material first. */
        Axe,
        /** Swords and axes both. */
        Any
    }

    private final FloatSetting range =
            settings().decimal("range", "Range", 0, 6, 0.1f, 4.5f).describedAs("How far away a target may be.");
    private final FloatSetting wallsRange = settings()
            .decimal("walls-range", "Walls range", 0, 6, 0.1f, 3)
            .describedAs("How far a target behind walls may be.");
    private final IntSetting maxDelay = settings()
            .integer("max-delay", "Hit delay (ticks)", 0, 20, 0)
            .describedAs("Ticks to wait between hits on top of the cooldown.");
    private final BooleanSetting players = settings().bool("players", "Players", true);
    private final BooleanSetting animals = settings().bool("animals", "Animals", false);
    private final BooleanSetting monsters = settings().bool("monsters", "Monsters", false);
    private final BooleanSetting others = settings().bool("others", "Other living things", false);
    private final BooleanSetting ignoreNamed = settings()
            .bool("ignore-named", "Ignore named mobs", true)
            .describedAs("Skips mobs a player gave a name tag (pets).");
    private final ChoiceSetting<RotationMode> rotation = settings()
            .choice("rotation", "Rotation", RotationMode.values(), RotationMode.Always, mode -> switch (mode) {
                case None -> "None";
                case Always -> "Always";
            });
    private final ChoiceSetting<SortPriority> priority = settings()
            .choice("priority", "Priority", SortPriority.values(), SortPriority.Closest, mode -> switch (mode) {
                case Closest -> "Closest";
                case LowestHealth -> "Lowest health";
            });
    private final ChoiceSetting<WeaponFamily> weapon = settings()
            .choice("weapon", "Weapon", WeaponFamily.values(), WeaponFamily.Any, mode -> switch (mode) {
                case Sword -> "Sword";
                case Axe -> "Axe";
                case Any -> "Any";
            });
    private final BooleanSetting autoSwitch = settings()
            .bool("auto-switch", "Auto switch", false)
            .describedAs("Picks a matching weapon from the hotbar before a hit.");
    private final BooleanSetting swapBack =
            settings().bool("swap-back", "Swap back", true).describedAs("Puts the old item back after a hit.");

    private final Utils.Timer swapTimer = new Utils.Timer();
    private int weaponSlot = -1;
    private boolean rotationSent;

    public KillAura() {
        super("killaura", "Kill Aura", "Attacks the entities around you.", MeteorCategory.COMBAT);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        weaponSlot = -1;
        rotationSent = false;
    }

    @Override
    protected void onDisable() {
        restoreSlot();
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

        List<EntityView> targets = EntityUtils.targets(
                game,
                range.get(),
                entity -> EntityUtils.combatTarget(entity, players.get(), animals.get(), monsters.get(), others.get())
                        && !(ignoreNamed.get()
                                && !entity.isPlayer()
                                && !entity.name().isEmpty()));
        if (targets.isEmpty()) {
            restoreSlot();
            rotationSent = false;
            return;
        }

        EntityView target = pick(game, self, targets);
        if (target == null) {
            return;
        }

        if (autoSwitch.get() && weapon.get() != WeaponFamily.Any) {
            pickWeapon(self);
        }

        if (rotation.get() == RotationMode.Always) {
            Rotations.Rotation aim = Rotations.toEntity(self.x(), self.eyeY(), self.z(), target);
            Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_MEDIUM, 1, false);
            if (!rotationSent) {
                // The first queued turn must ride the next movement packet before the swing.
                rotationSent = true;
                return;
            }
        } else {
            rotationSent = false;
        }

        if (!ready(game)) {
            return;
        }
        if (self.attack(target.id())) {
            swapTimer.reset();
            if (swapBack.get()) {
                restoreSlot();
            }
        }
    }

    private EntityView pick(MeteorGame game, SelfView self, List<EntityView> targets) {
        for (EntityView entity : targets) {
            double distance = entity.distanceTo(self.x(), self.y(), self.z());
            boolean behindWalls = distance > wallsRange.get();
            if (behindWalls && !EntityUtils.isVisible(game.worldView(), self, entity)) {
                continue;
            }
            if (priority.get() == SortPriority.LowestHealth) {
                // The list is nearest first; for health, scan for the weakest visible one.
                EntityView weakest = entity;
                for (EntityView other : targets) {
                    if (other.health() > 0 && other.health() < weakest.health()) {
                        weakest = other;
                    }
                }
                if (EntityUtils.isVisible(game.worldView(), self, weakest)
                        || weakest.distanceTo(self.x(), self.y(), self.z()) <= wallsRange.get()) {
                    return weakest;
                }
                continue;
            }
            return entity;
        }
        return null;
    }

    private boolean ready(MeteorGame game) {
        if (game.attackStrength() < 1.0f) {
            return false;
        }
        return maxDelay.get() <= 0 || swapTimer.elapsed() >= maxDelay.get() * 50L;
    }

    private void pickWeapon(SelfView self) {
        if (weaponSlot >= 0 && self.selectedSlot() == weaponSlot) {
            return;
        }
        String suffix =
                switch (weapon.get()) {
                    case Sword -> "_sword";
                    case Axe -> "_axe";
                    case Any -> "_sword";
                };
        int found = -1;
        for (int i = 0; i < 9; i++) {
            String itemId = self.slot(i).itemId();
            if (itemId.endsWith(suffix)) {
                found = i;
                break;
            }
        }
        if (found >= 0 && found != self.selectedSlot()) {
            weaponSlot = self.selectedSlot();
            InvUtils.select(self, found);
        }
    }

    private void restoreSlot() {
        if (weaponSlot >= 0) {
            MeteorGame game = meteor();
            if (game != null && game.self() != null) {
                InvUtils.select(game.self(), weaponSlot);
            }
            weaponSlot = -1;
        }
    }
}
