package gregtech.machine.reactor;

import gregtech.cover.Adjustable;
import gregtech.registry.GTReactors;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** A core for four rods. Selector covers can switch off each of them: 1, 2, 4 and 8 stand for the slots. */
public final class LargeReactorCoreBlockEntity extends ReactorCoreBlockEntity implements Adjustable {
    public LargeReactorCoreBlockEntity(BlockPos pos, BlockState state) {
        super(GTReactors.LARGE_CORE_ENTITY.get(), pos, state);
    }

    @Override
    public void adjust(int setting) {
        if (process().mode() == setting) return;
        process().setMode(setting);
        setChanged();
    }

    @Override
    public int setting() {
        return process().mode();
    }
}
