package gregtech.logistics;

import gregtech.registry.GTLogistics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Only there so that covers can hang on the wire. */
public final class LogisticsWireBlockEntity extends BlockEntity {
    public LogisticsWireBlockEntity(BlockPos pos, BlockState state) {
        super(GTLogistics.WIRE_ENTITY.get(), pos, state);
    }
}
