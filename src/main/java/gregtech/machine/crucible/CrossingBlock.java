package gregtech.machine.crucible;

import gregtech.machine.MachineDefinition;
import gregtech.tool.ToolProperties;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;
import java.util.Set;

/**
 * A channel that connects crucibles with faucets and molds that are not next to them. It holds nothing itself.
 *
 * <p>Redstone from above or below goes on to its sides, which opens the faucets there.
 */
public final class CrossingBlock extends FoundryBlock implements MetalSource {
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    /** The order in which the original looks for a crucible. */
    static final List<Direction> SIDES = List.of(Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST);

    private static final VoxelShape SHAPE = box(0, 1, 0, 16, 6, 16);
    private static final int WEAK_SIGNAL = 1;

    public CrossingBlock(MachineDefinition definition) {
        super(definition, BlockBehaviour.Properties.of().requiresCorrectToolForDrops());
        registerDefaultState(defaultBlockState().setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(POWERED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(POWERED, isPowered(context.getLevel(), context.getClickedPos()));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public boolean pour(Level level, BlockPos pos, Direction side, MetalTaker taker, Set<BlockPos> visited) {
        if (!visited.add(pos.immutable())) return false;
        for (Direction next : SIDES) {
            if (next != side && MetalSource.pourFrom(level, pos, next, taker, visited)) return true;
        }
        return false;
    }

    private static boolean isPowered(Level level, BlockPos pos) {
        return level.hasSignal(pos.above(), Direction.UP) || level.hasSignal(pos.below(), Direction.DOWN);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour, BlockPos neighbourPos, boolean movedByPiston) {
        if (level.isClientSide) return;
        boolean powered = isPowered(level, pos);
        if (powered != state.getValue(POWERED)) level.setBlockAndUpdate(pos, state.setValue(POWERED, powered));
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    /** @param direction from the block that asks to this one */
    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(POWERED) && direction.getAxis().isHorizontal() ? WEAK_SIGNAL : 0;
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        return 0;
    }
}
