package gregtech.machine.multiblock.power;

import gregtech.machine.MachineDefinition;
import gregtech.machine.multiblock.MultiblockMainBlock;
import gregtech.machine.rotation.RotatingBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import org.jetbrains.annotations.Nullable;

/** The main block of a large turbine or dynamo. It can point in all six directions, and something turns in there. */
public abstract class LargeConverterBlock extends MultiblockMainBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    /** Whether it ran in the last 64 ticks. As in the original, one that falls apart keeps its last state. */
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    private static final float VOLUME = 1;

    protected LargeConverterBlock(MachineDefinition definition) {
        super(definition);
        registerDefaultState(defaultBlockState().setValue(ACTIVE, false));
    }

    @Override
    public final DirectionProperty facingProperty() {
        return FACING;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, facingTowardsPlayer(context));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ACTIVE);
    }

    @Override
    public abstract LargeConverterBlockEntity newBlockEntity(BlockPos pos, BlockState state);

    @Override
    public final <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (!level.isClientSide) return super.getTicker(level, state, type);
        return (tickLevel, pos, tickState, machine) -> {
            if (tickState.getValue(ACTIVE)) RotatingBlockEntity.rattle(tickLevel, pos, VOLUME);
        };
    }

    protected final long input() {
        return definition().parameters().getLong("gt.input");
    }

    protected final long output() {
        return definition().parameters().getLong("gt.output");
    }
}
