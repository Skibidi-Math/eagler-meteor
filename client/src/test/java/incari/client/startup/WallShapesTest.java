package incari.client.startup;

import static org.assertj.core.api.Assertions.assertThat;

import incari.client.testing.TestPlatform;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Walls of different stones share their shapes, and the shapes are still each state's own. */
class WallShapesTest {

    @BeforeAll
    static void bootstrap() {
        TestPlatform.install();
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void wallsOfDifferentStonesShareEachShape() {
        for (BlockState cobblestone :
                Blocks.COBBLESTONE_WALL.getStateDefinition().getPossibleStates()) {
            BlockState brick = Blocks.BRICK_WALL.withPropertiesOf(cobblestone);
            assertThat(shape(brick)).as("%s", cobblestone).isSameAs(shape(cobblestone));
            assertThat(brick.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO))
                    .isSameAs(cobblestone.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO));
        }
    }

    @Test
    void eachStateKeepsItsOwnShape() {
        BlockState postOnly = state(true, WallSide.NONE, WallSide.NONE);
        assertThat(shape(postOnly).bounds()).isEqualTo(new AABB(0.25, 0, 0.25, 0.75, 1, 0.75));
        BlockState lowNorth = state(false, WallSide.LOW, WallSide.NONE);
        assertThat(shape(lowNorth).bounds()).isEqualTo(new AABB(0.3125, 0, 0, 0.6875, 0.875, 0.6875));
        BlockState tallSouth = state(false, WallSide.NONE, WallSide.TALL);
        assertThat(shape(tallSouth).bounds()).isEqualTo(new AABB(0.3125, 0, 0.3125, 0.6875, 1, 1));
        // A different stone, the same answers.
        assertThat(shape(Blocks.ANDESITE_WALL.withPropertiesOf(lowNorth)).bounds())
                .isEqualTo(shape(lowNorth).bounds());
    }

    private static BlockState state(boolean up, WallSide north, WallSide south) {
        return Blocks.COBBLESTONE_WALL
                .defaultBlockState()
                .setValue(WallBlock.UP, up)
                .setValue(WallBlock.NORTH, north)
                .setValue(WallBlock.SOUTH, south)
                .setValue(WallBlock.EAST, WallSide.NONE)
                .setValue(WallBlock.WEST, WallSide.NONE);
    }

    private static net.minecraft.world.phys.shapes.VoxelShape shape(BlockState state) {
        return state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, CollisionContext.empty());
    }
}
