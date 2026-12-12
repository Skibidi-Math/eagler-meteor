package meteorport.features.antivoid;

import incari.framework.event.Events;
import incari.framework.event.PlayerMove;
import incari.framework.setting.ChoiceSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;

/**
 * AntiVoid: attempts to prevent you from falling into the void, Meteor's way.
 *
 * <p>While your feet sit in the band just below the world floor (fifteen blocks deep at most),
 * Jump mode jumps you back up and Flight mode keeps you hovering. The world floor comes from the
 * dimension: {@code minecraft:overworld} starts at Y -64, the other dimensions at Y 0.
 *
 * <p>Known gaps against Meteor 1:1: Meteor's Flight mode toggles its own Flight module on and
 * off; the port has no cross-module access, so Flight mode hovers in place instead (zeroing the
 * downward velocity of every step while in the band). The dimension floor is a fixed table - a
 * server with a custom minimum build height confuses it.
 */
public final class AntiVoid extends MeteorModule {

    private enum Mode {
        /** Keeps you hovering once you dip below the world floor. */
        Flight,
        /** Jumps whenever you dip below the world floor. */
        Jump
    }

    private final ChoiceSetting<Mode> mode = settings().choice(
            "mode", "Mode", Mode.values(), Mode.Jump, value -> switch (value) {
                case Flight -> "Flight";
                case Jump -> "Jump";
            });

    public AntiVoid() {
        super("anti-void", "Anti Void", "Attempts to prevent you from falling into the void.", MeteorCategory.MOVEMENT);
        tickEveryTick();
        on(Events.MOVE, this::onMove);
    }

    @Override
    protected void onTick() {
        if (mode.get() != Mode.Jump) {
            return;
        }
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead() || "spectator".equals(self.gameMode())) {
            return;
        }
        double minY = floorY(game);
        double y = self.y();
        if (y > minY || y < minY - 15) {
            return;
        }
        // Meteor re-jumps every tick inside the band; the jump itself lifts, so this
        // keeps the ascent going until you clear the void floor.
        self.jump();
    }

    private void onMove(PlayerMove move) {
        if (mode.get() != Mode.Flight) {
            return;
        }
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead() || "spectator".equals(self.gameMode())) {
            return;
        }
        double minY = floorY(game);
        if (self.y() > minY || self.y() < minY - 15) {
            return;
        }
        if (move.y() < 0) {
            move.setY(0);
        }
    }

    private double floorY(MeteorGame game) {
        WorldView world = game.worldView();
        if (world != null && "minecraft:overworld".equals(world.dimension())) {
            return -64;
        }
        return 0;
    }
}
