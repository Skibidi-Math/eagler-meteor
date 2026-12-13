package meteorport.features.endermanlook;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.IntSetting;
import java.util.List;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.EntityView;
import meteorport.game.SelfView;
import meteorport.util.Rotations;

/**
 * Enderman Look: either stares at every enderman, or never lets your eyes meet one.
 *
 * <p>Away mode watches your view vector against the line to each enderman's head; the moment
 * they'd meet (the same angle test the game's {@code Enderman.isBeingStaredBy} uses) it queues a
 * rotation looking straight down on the movement packets, so the server never sees you look at
 * it. Stun mode instead turns to an angered enderman's head to hold it in place. At mode turns
 * toward every enderman's head so you can farm their gaze safely.
 *
 * <p>Known gaps against Meteor 1:1: the angered check needs entity state reads
 * (docs/meteor/PATCHES.md, P-17; Meteor asks {@code Enderman.isCreepy()}), so stun mode treats
 * every enderman as angered, and the pumpkin-on-head exemption reads the head slot instead of
 * the game's disguise tag.
 */
public final class EndermanLook extends MeteorModule {

    private enum Mode {
        /** Avoid meeting their eyes. */
        Away("Away"),
        /** Look at every enderman. */
        At("At");

        private final String label;

        Mode(String label) {
            this.label = label;
        }
    }

    private static final String ENDERMAN = "minecraft:enderman";

    private final ChoiceSetting<Mode> mode =
            settings().choice("look-mode", "Look mode", Mode.values(), Mode.Away, value -> value.label);
    private final BooleanSetting stun = settings()
            .bool("stun-hostiles", "Stun hostiles", true)
            .describedAs("Stares back at angered endermen to freeze them.")
            .visibleWhen(() -> mode.get() == Mode.Away);
    private final IntSetting range =
            settings().integer("range", "Range", 1, 32, 16).describedAs("How far away an enderman still counts.");

    public EndermanLook() {
        super("endermanlook", "Enderman Look", "Avoids or holds the endermen's stare.", MeteorCategory.WORLD);
        tickEveryTick();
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
        if (self.slot(39).itemId().contains("carved_pumpkin")) {
            return;
        }

        List<EntityView> endermen = game.entities();
        for (EntityView entity : endermen) {
            if (entity.dead()
                    || !entity.type().equals(ENDERMAN)
                    || entity.distanceTo(self.x(), self.y(), self.z()) > range.get()) {
                continue;
            }
            double eyeX = self.x();
            double eyeY = self.eyeY();
            double eyeZ = self.z();
            double headX = entity.x();
            double headY = entity.y() + entity.eyeHeight();
            double headZ = entity.z();

            if (mode.get() == Mode.At) {
                Rotations.Rotation aim = Rotations.to(eyeX, eyeY, eyeZ, headX, headY, headZ);
                Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_LOW, 2, false);
                return;
            }

            boolean staring = staringAt(self, headX, headY, headZ);
            // isCreepy() isn't on the facade (P-17): an enderman walking toward you is the
            // anger proxy - calm ones stand still, and staring back at calm ones angers them.
            double toX = self.x() - entity.x();
            double toZ = self.z() - entity.z();
            double approaching = entity.velX() * toX + entity.velZ() * toZ;
            boolean angered = approaching > 0.002;
            if (staring && stun.get() && angered) {
                Rotations.Rotation aim = Rotations.to(eyeX, eyeY, eyeZ, headX, headY, headZ);
                Rotations.queue(aim.yaw(), aim.pitch(), Rotations.PRIORITY_LOW, 2, false);
            } else if (staring) {
                Rotations.queue(self.yaw(), 90.0f, Rotations.PRIORITY_LOW, 2, false);
            }
        }
    }

    /** The game's stare test: the view vector against the line to the head, within the cone. */
    private boolean staringAt(SelfView self, double x, double y, double z) {
        double yawRad = Math.toRadians(self.yaw());
        double pitchRad = Math.toRadians(self.pitch());
        double viewX = -Math.sin(yawRad) * Math.cos(pitchRad);
        double viewY = -Math.sin(pitchRad);
        double viewZ = Math.cos(yawRad) * Math.cos(pitchRad);

        double dx = x - self.x();
        double dy = y - self.eyeY();
        double dz = z - self.z();
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 0.0001) {
            return false;
        }
        double dot = viewX * dx / length + viewY * dy / length + viewZ * dz / length;
        return dot > 1.0 - 0.025 / length;
    }
}
