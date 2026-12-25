package gregtech.machine.extender;

import gregtech.machine.MachineDefinition;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Every side of it stands for the block on the opposite side, so three ways cross in it without touching each other. */
public final class BridgeBlock extends RelayBlock {
    public BridgeBlock(MachineDefinition definition, Kind kind) {
        super(definition, kind);
    }

    @Override
    @Nullable Direction targetOf(BlockState state, @Nullable Direction side) {
        return side == null ? null : side.getOpposite();
    }
}
