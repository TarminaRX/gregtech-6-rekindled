package gregtech.machine.multiblock.special;

import gregtech.machine.MachineDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

/**
 * The main block of a lightning rod, which gives electricity downwards.
 *
 * <p>As in the original, wires do not connect to it. Whatever takes the electricity has to be right below.
 */
public final class LightningRodBlock extends UprightMainBlock {
    public LightningRodBlock(MachineDefinition definition) {
        super(definition);
    }

    /** What a stroke of lightning gives. */
    long capacity() {
        return definition().parameters().getLong("gt.capacity");
    }

    @Override
    public DirectionProperty facingProperty() {
        return DOWNWARDS;
    }

    @Override
    public LightningRodBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LightningRodBlockEntity(pos, state);
    }
}
