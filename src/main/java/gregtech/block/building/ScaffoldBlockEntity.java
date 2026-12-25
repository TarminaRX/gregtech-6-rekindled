package gregtech.block.building;

import gregtech.registry.GTScaffolds;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Gives covers a place to hang on. */
public final class ScaffoldBlockEntity extends BlockEntity {
    public ScaffoldBlockEntity(BlockPos pos, BlockState state) {
        super(GTScaffolds.SCAFFOLD_ENTITY.get(), pos, state);
    }
}
