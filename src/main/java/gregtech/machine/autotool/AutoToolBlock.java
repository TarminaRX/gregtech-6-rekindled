package gregtech.machine.autotool;

import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

/** Uses a tool on the block in front of it. It can point in all six directions. */
public abstract class AutoToolBlock extends MachineBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;

    protected AutoToolBlock(MachineDefinition definition) {
        super(definition);
    }

    /** Recommended size of the packets of energy that it takes. */
    public final long input() {
        return definition().parameters().getLong("gt.input");
    }

    /** What its tool is as good as. */
    public final int quality() {
        return definition().parameters().getInt("gt.quality");
    }

    @Override
    public final DirectionProperty facingProperty() {
        return FACING;
    }

    @Override
    public final BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, facingTowardsPlayer(context));
    }
}
