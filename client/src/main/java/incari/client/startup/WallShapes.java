package incari.client.startup;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Wall shapes made once for every kind of wall. Each of the game's 25 or so walls builds the same
 * 2 x 162 shapes, joining up to five boxes for each, which was a twentieth of a warm start in the
 * browser. The shapes depend only on the post's height, the wall's top and the state's post and
 * sides, so walls of different stones can share them, as blocks already share the game's constant
 * shapes (a shape is never changed once made).
 *
 * <p>Bootstrap only, on one thread.
 */
public final class WallShapes {

    private static final Map<Key, VoxelShape> SHAPES = new HashMap<>();

    private record Key(float postHeight, float wallTop, int sides) {}

    private WallShapes() {}

    /**
     * Hook ({@code WallBlock.makeShapes}): the shape for {@code state} with this post height and
     * wall top, made by {@code make} only if no wall has made it yet.
     */
    public static VoxelShape shape(float postHeight, float wallTop, BlockState state, Supplier<VoxelShape> make) {
        Key key = new Key(postHeight, wallTop, sides(state));
        VoxelShape shape = SHAPES.get(key);
        if (shape == null) {
            shape = make.get();
            SHAPES.put(key, shape);
        }
        return shape;
    }

    /** The state's post and four sides as one number (1 bit, then 2 bits a side). */
    private static int sides(BlockState state) {
        return (state.getValue(WallBlock.UP) ? 1 : 0)
                | side(state.getValue(WallBlock.NORTH)) << 1
                | side(state.getValue(WallBlock.EAST)) << 3
                | side(state.getValue(WallBlock.SOUTH)) << 5
                | side(state.getValue(WallBlock.WEST)) << 7;
    }

    private static int side(WallSide side) {
        return side.ordinal();
    }
}
