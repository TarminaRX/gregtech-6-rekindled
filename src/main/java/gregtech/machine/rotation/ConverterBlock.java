package gregtech.machine.rotation;

import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.tool.ToolTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

/** A turbine, transformer, engine, dynamo and the like: a block that can point in all six directions and may have a shaft. */
public abstract class ConverterBlock extends MachineBlock implements ToolTarget, RotationPort {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;

    private final int flammability;

    protected ConverterBlock(MachineDefinition definition) {
        super(definition);
        this.flammability = definition.parameters().getInt("gt.flammability");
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
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return flammability;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return flammability;
    }
}
