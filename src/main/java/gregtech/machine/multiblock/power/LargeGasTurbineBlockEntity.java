package gregtech.machine.multiblock.power;

import gregtech.energy.EnergyType;
import gregtech.machine.multiblock.process.LargeGasTurbineProcess;
import gregtech.machine.multiblock.process.ProcessTank;
import gregtech.registry.LargePowerMachines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.stream.Stream;

/** Connects a {@link LargeGasTurbineProcess} to the world. */
public final class LargeGasTurbineBlockEntity extends LargeConverterBlockEntity {
    private final LargeGasTurbineProcess<Fluid> process;
    private final IFluidHandler tanks = new Tanks();

    public LargeGasTurbineBlockEntity(BlockPos pos, BlockState state) {
        super(LargePowerMachines.GAS_TURBINE_ENTITY.get(), pos, state, EnergyType.ROTATION);
        process = ((LargeTurbineBlock.Gas) state.getBlock()).createProcess();
    }

    public LargeGasTurbineProcess<Fluid> process() {
        return process;
    }

    @Override
    protected void convert() {
        process.tick(this);
    }

    @Override
    protected boolean isActive() {
        return process.isActive();
    }

    @Override
    protected boolean hasContents() {
        return process.energy() > 0 || !process.fuelTank().isEmpty();
    }

    @Override
    protected BlockState lookOf(BlockState state, boolean formed) {
        return state.setValue(LargeTurbineBlock.FORMED, formed);
    }

    @Override
    public boolean isStopped() {
        return process.isStopped();
    }

    @Override
    public void setStopped(boolean stopped) {
        process.setStopped(stopped);
        setChanged();
    }

    public IFluidHandler fluidAccess(@Nullable Direction side) {
        return tanks;
    }

    @Override
    public IFluidHandler partFluids(BlockPos part, @Nullable Direction side) {
        return tanks;
    }

    private final class Tanks extends MainTanks {
        @Override
        List<View> views() {
            return Stream.concat(Stream.of(process.fuelTank()), process.exhaustTanks().stream()).map(View::of).toList();
        }

        @Override
        boolean accepts(FluidStack fluid) {
            return process.accepts(fluid.getFluid());
        }

        @Override
        long add(Fluid fluid, long amount, boolean simulate) {
            if (simulate) return process.fuelTank().room(fluid, amount);
            setChanged();
            return process.fuelTank().fill(fluid, amount);
        }

        private @Nullable ProcessTank<Fluid> exhaustOf(Fluid fluid) {
            for (ProcessTank<Fluid> tank : process.exhaustTanks()) if (!tank.isEmpty() && tank.fluid() == fluid) return tank;
            return null;
        }

        @Override
        @Nullable View offered(@Nullable Fluid wanted) {
            ProcessTank<Fluid> tank = wanted == null ? process.tankToDrain(level.getServer().getTickCount()) : exhaustOf(wanted);
            return tank == null ? null : View.of(tank);
        }

        @Override
        void remove(Fluid fluid, long amount) {
            exhaustOf(fluid).drain(amount);
            setChanged();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("energy", process.energy());
        tag.putBoolean("stopped", process.isStopped());
        tag.put("fuel", MainTanks.save(process.fuelTank()));
        for (int i = 0; i < process.exhaustTanks().size(); i++) tag.put("exhaust_" + i, MainTanks.save(process.exhaustTanks().get(i)));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        process.load(tag.getLong("energy"), tag.getBoolean("stopped"));
        MainTanks.load(process.fuelTank(), tag.getCompound("fuel"));
        for (int i = 0; i < process.exhaustTanks().size(); i++) MainTanks.load(process.exhaustTanks().get(i), tag.getCompound("exhaust_" + i));
    }
}
