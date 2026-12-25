package gregtech.machine.multiblock.special;

import gregtech.machine.MachineDefinition;
import gregtech.machine.multiblock.MultiblockMainBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

/** A main block whose front can only be on top, or only at the bottom. No wrench can turn it. */
abstract class UprightMainBlock extends MultiblockMainBlock {
    // No block is ever placed with its front in the north. But Minecraft wants two values at least, and MachineBlock starts with this one.
    static final DirectionProperty UPWARDS = DirectionProperty.create("facing", Direction.UP, Direction.NORTH);
    static final DirectionProperty DOWNWARDS = DirectionProperty.create("facing", Direction.DOWN, Direction.NORTH);

    private final Direction front;

    UprightMainBlock(MachineDefinition definition) {
        super(definition);
        front = facingProperty() == UPWARDS ? Direction.UP : Direction.DOWN;
        registerDefaultState(defaultBlockState().setValue(facingProperty(), front));
    }

    /** Either {@link #UPWARDS} or {@link #DOWNWARDS}. */
    @Override
    public abstract DirectionProperty facingProperty();

    @Override
    public final boolean canTurn(BlockState state) {
        return false;
    }

    @Override
    public final BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState();
    }
}
