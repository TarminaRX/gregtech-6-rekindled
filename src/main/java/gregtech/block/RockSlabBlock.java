package gregtech.block;

import gregtech.registry.GTSlabs;
import gregtech.tool.WrenchItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Half a block of rock against any of the six sides. Where a side is clicked decides which one it is, like with a wrench.
 *
 * <p>Unlike with wood, a click with a second one does not make a whole block. In the original, the class for rocks takes
 * all clicks for its moss.
 */
public final class RockSlabBlock extends RockBlock {
    /** The side of the block that it fills. */
    public static final DirectionProperty SIDE = BlockStateProperties.FACING;

    private static final VoxelShape[] SHAPES = {
            Block.box(0, 0, 0, 16, 8, 16), Block.box(0, 8, 0, 16, 16, 16),
            Block.box(0, 0, 0, 16, 16, 8), Block.box(0, 0, 8, 16, 16, 16),
            Block.box(0, 0, 0, 8, 16, 16), Block.box(8, 0, 0, 16, 16, 16)};

    public RockSlabBlock(RockType rock, RockShape shape) {
        super(rock, shape, true);
        registerDefaultState(defaultBlockState().setValue(SIDE, Direction.DOWN));
    }

    @Override
    protected BlockState reshaped(BlockState state, RockShape other) {
        return GTSlabs.rocks().get(rock()).get(other).get().defaultBlockState().setValue(SIDE, state.getValue(SIDE));
    }

    @Override
    protected boolean isWhole() {
        return false;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SIDE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(SIDE).get3DDataValue()];
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    /** The middle of a face puts the slab flat onto it, an edge against that edge, and a corner to the far side. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        BlockPos clicked = context.replacingClickedOnBlock() ? context.getClickedPos() : context.getClickedPos().relative(face.getOpposite());
        Direction target = WrenchItem.targetSide(face, context.getClickLocation().subtract(Vec3.atLowerCornerOf(clicked)));
        return defaultBlockState().setValue(SIDE, target.getAxis() == face.getAxis() ? target.getOpposite() : target);
    }
}
