package gregtech.machine.crucible;

import gregtech.machine.melting.MoldProcess;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTCrucibles;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** A basin casts nine units into one block, whatever the metal. */
public final class BasinBlockEntity extends CastingBlockEntity {
    public BasinBlockEntity(BlockPos pos, BlockState state) {
        super(GTCrucibles.BASIN_ENTITY.get(), pos, state, processOf((BasinBlock) state.getBlock()));
    }

    private static MoldProcess processOf(BasinBlock block) {
        return new MoldProcess(block.material(), block.isAcidProof(), MaterialCatalog.get().form(BasinBlock.CASTING));
    }
}
