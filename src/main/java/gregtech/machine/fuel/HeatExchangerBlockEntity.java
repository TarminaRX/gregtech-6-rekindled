package gregtech.machine.fuel;

import gregtech.energy.EnergyType;
import gregtech.machine.burningbox.Flames;
import gregtech.registry.GTBurners;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;

/** Heats the block above, and pushes the cold fluid out of its front. */
public final class HeatExchangerBlockEntity extends FuelConverterBlockEntity<HeatExchangerProcess<Fluid>> {
    public HeatExchangerBlockEntity(BlockPos pos, BlockState state) {
        super(GTBurners.HEAT_EXCHANGER_ENTITY.get(), pos, state, ((HeatExchangerBlock) state.getBlock()).createProcess());
    }

    @Override
    protected Direction outlet() {
        return getBlockState().getValue(HeatExchangerBlock.FACING);
    }

    @Override
    public void emit(long amount) {
        neighbours().insert(Direction.UP, EnergyType.HEAT, 1, amount);
        Flames.leakFrom(level, worldPosition, process().efficiency());
    }

    @Override
    public boolean blowsAway(Fluid fluid) {
        return false;
    }

    @Override
    public boolean couldWork() {
        return process().isActive() || !process().input().isEmpty();
    }
}
