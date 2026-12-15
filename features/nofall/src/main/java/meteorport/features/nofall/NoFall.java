package meteorport.features.nofall;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.HitView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;
import meteorport.util.InvUtils;
import meteorport.util.Rotations;

/**
 * NoFall: attempts to prevent you from taking fall damage, Meteor's way.
 *
 * <p>The port's always-on half resets your fall distance every tick you fall, so the client never
 * counts a fall while the module holds. The bucket clutch (Place mode) is the working recovery:
 * past the danger threshold it finds a water bucket in the hotbar, turns your rotations toward the
 * ground under you, places the water there, and scoops it back up once you've landed. AirPlace
 * mode drops a block straight under your feet instead, before damage or before death per its
 * option.
 *
 * <p>Known gaps against Meteor 1:1: Packet and NoGround modes rewrite the on-ground flag inside
 * the move packets, which needs packet construction (PATCHES, P-09); until the hook lands they
 * hold the client's fall counter down but cannot stop the server's own damage - use AirPlace or
 * Place for real protection. Anti-bounce on slime blocks and beds needs a landing hook (P-16).
 * The placed-item choice is folded to the water bucket, anchoring (centring the player) needs a
 * position setter, and the mace pause keeps its setting.
 */
public final class NoFall extends MeteorModule {

    private enum Mode {
        /** Spoof on-ground in the move packets (needs P-09; resets fall distance meanwhile). */
        Packet,
        /** Never claim ground (needs P-09; resets fall distance meanwhile). */
        NoGround,
        /** Place a block straight below you while falling. */
        AirPlace,
        /** The water bucket clutch. */
        Place
    }

    private enum AirPlaceMode {
        /** Places before you would take damage. */
        BeforeDamage,
        /** Places before the fall could kill you. */
        BeforeDeath
    }

    private static final String WATER_BUCKET = "minecraft:water_bucket";
    private static final String MACE = "minecraft:mace";

    private final ChoiceSetting<Mode> mode = settings()
            .choice("mode", "Mode", Mode.values(), Mode.Packet, value -> switch (value) {
                case Packet -> "Packet";
                case NoGround -> "No ground";
                case AirPlace -> "Air place";
                case Place -> "Place";
            });
    private final ChoiceSetting<AirPlaceMode> airPlaceMode = settings()
            .choice(
                    "air-place-mode",
                    "Air place mode",
                    AirPlaceMode.values(),
                    AirPlaceMode.BeforeDamage,
                    value -> switch (value) {
                        case BeforeDamage -> "Before damage";
                        case BeforeDeath -> "Before death";
                    });
    private final BooleanSetting pauseOnMace = settings()
            .bool("pause-on-mace", "Pause on mace", true)
            .describedAs("Pauses NoFall while a mace is in your hand, to keep its smash.");

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final BooleanSetting antiBounce = settings()
            .bool("anti-bounce", "Anti bounce", true)
            .describedAs("Disables bouncing on landing (needs the landing hook, P-16).");

    private final BooleanSetting bucketScoop = settings()
            .bool("bucket-scoop", "Bucket scoop", true)
            .describedAs("Picks the placed water back up after landing.");

    private boolean scooping;

    public NoFall() {
        super("no-fall", "No Fall", "Attempts to prevent you from taking fall damage.", MeteorCategory.MOVEMENT);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        scooping = false;
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || world == null || self.dead() || "spectator".equals(self.gameMode())) {
            return;
        }
        if (pauseOnMace.get() && MACE.equals(self.heldItemId())) {
            return;
        }

        // The client's count is captured first; Packet/NoGround hold the client's counter down
        // (all they can do until P-09). The recovery modes must see the real fall distance, so
        // they never reset it: their triggers compare this fall against the damage threshold.
        float fallDistance = self.fallDistance();

        switch (mode.get()) {
            case Packet, NoGround -> self.setFallDistance(0); // needs hook P-09 for a server effect
            case AirPlace -> airPlace(self, world, fallDistance);
            case Place -> bucketClutch(game, self, world, fallDistance);
        }
    }

    private void airPlace(SelfView self, WorldView world, float fallDistance) {
        float totalHealth = self.health() + self.absorption();
        float threshold = airPlaceMode.get() == AirPlaceMode.BeforeDamage ? 2 : Math.max(totalHealth, 2);
        if (fallDistance <= threshold || self.onGround()) {
            return;
        }
        int x = (int) Math.floor(self.x());
        int z = (int) Math.floor(self.z());
        int cellY = (int) Math.floor(self.y()) - 1;
        if (!world.block(x, cellY - 1, z).isSolid()) {
            return; // nothing to click against
        }
        Rotations.Rotation aim = Rotations.to(self.x(), self.eyeY(), self.z(), x + 0.5, cellY - 1 + 1, z + 0.5);
        Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_HIGH, 1, false);
        self.useBlock(x, cellY - 1, z, "up", false);
    }

    private void bucketClutch(MeteorGame game, SelfView self, WorldView world, float fallDistance) {
        double speedY = self.velY();
        if (scooping) {
            scoop(self, world);
            return;
        }
        if (speedY >= 0 || (fallDistance <= 3 && speedY > -0.6) || self.touchingWater()) {
            return;
        }
        int bucket = InvUtils.findHotbar(self, WATER_BUCKET);
        if (bucket < 0) {
            return;
        }

        HitView hit = game.worldView().raycast(self.x(), self.eyeY(), self.z(), 0, -1, 0, 8);
        if (!"block".equals(hit.kind())) {
            return;
        }
        Rotations.Rotation aim = Rotations.to(self.x(), self.eyeY(), self.z(), hit.x(), hit.y(), hit.z());
        Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_HIGH, 1, false);
        InvUtils.select(self, bucket);
        if (self.useBlock(hit.blockX(), hit.blockY(), hit.blockZ(), "up", false)) {
            scooping = true;
        }
    }

    private void scoop(SelfView self, WorldView world) {
        if (!self.onGround()) {
            return;
        }
        int x = (int) Math.floor(self.x());
        int y = (int) Math.floor(self.y()) - 1;
        int z = (int) Math.floor(self.z());
        if (!world.block(x, y, z).id().contains("water")) {
            scooping = false;
            return;
        }
        if (bucketScoop.get()) {
            int bucket = InvUtils.findHotbar(self, WATER_BUCKET);
            if (bucket >= 0) {
                InvUtils.select(self, bucket);
                self.useBlock(x, y, z, "up", false);
            }
        }
        scooping = false;
    }
}
