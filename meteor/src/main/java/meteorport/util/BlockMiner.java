package meteorport.util;

import meteorport.MeteorGame;
import meteorport.game.BlockStateView;
import meteorport.game.SelfView;
import meteorport.game.WorldView;

/**
 * Breaks blocks with destroy packets. An instant break needs one packet; a slower block gets the
 * start and stop pair, after which the server finishes it by itself, one block at a time.
 */
public final class BlockMiner {

    private static final int GIVE_UP_TICKS = 600;
    private static final double REACH = 5.0;

    private boolean busy;
    private int busyX;
    private int busyY;
    private int busyZ;
    private int age;

    public void reset() {
        busy = false;
    }

    /** Once a tick, before {@link #mine}: notices that the slow block is gone or never will be. */
    public void tick(WorldView world) {
        if (busy && (world.block(busyX, busyY, busyZ).isAir() || ++age > GIVE_UP_TICKS)) {
            busy = false;
        }
    }

    /**
     * Breaks the block at this position, or keeps waiting on it.
     *
     * @return false if it's out of reach, or the server is still busy with another block
     */
    public boolean mine(MeteorGame game, SelfView self, BlockStateView block, int x, int y, int z) {
        double dx = self.x() - Math.max(x, Math.min(self.x(), x + 1.0));
        double dy = self.eyeY() - Math.max(y, Math.min(self.eyeY(), y + 1.0));
        double dz = self.z() - Math.max(z, Math.min(self.z(), z + 1.0));
        if (dx * dx + dy * dy + dz * dz > REACH * REACH) {
            return false;
        }
        if ("creative".equals(self.gameMode()) || block.hardness() == 0) {
            game.sendPlayerAction("start", x, y, z, "up");
            return true;
        }
        if (busy) {
            return x == busyX && y == busyY && z == busyZ;
        }
        game.sendPlayerAction("start", x, y, z, "up");
        game.sendPlayerAction("stop", x, y, z, "up");
        busy = true;
        busyX = x;
        busyY = y;
        busyZ = z;
        age = 0;
        return true;
    }
}
