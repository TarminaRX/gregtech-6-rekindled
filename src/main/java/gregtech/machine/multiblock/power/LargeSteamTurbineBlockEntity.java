package gregtech.machine.multiblock.power;

import gregtech.energy.EnergyType;
import gregtech.machine.multiblock.process.LargeSteamTurbineProcess;
import gregtech.registry.GTFluids;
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

/** Connects a {@link LargeSteamTurbineProcess} to the world. */
public final class LargeSteamTurbineBlockEntity extends LargeConverterBlockEntity {
    private final LargeSteamTurbineProcess process;
    private final IFluidHandler tanks = new Tanks();
    private boolean stopped;

    public LargeSteamTurbineBlockEntity(BlockPos pos, BlockState state) {
        super(LargePowerMachines.STEAM_TURBINE_ENTITY.get(), pos, state, EnergyType.ROTATION);
        process = ((LargeTurbineBlock.Steam) state.getBlock()).createProcess();
    }

    public LargeSteamTurbineProcess process() {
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
        LargeSteamTurbineProcess.State state = process.state();
        return state.steam() > 0 || state.energy() > 0 || state.energyNextTick() > 0;
    }

    @Override
    protected BlockState lookOf(BlockState state, boolean formed) {
        return state.setValue(LargeTurbineBlock.FORMED, formed);
    }

    @Override
    public boolean isStopped() {
        return stopped;
    }

    @Override
    public void setStopped(boolean stopped) {
        this.stopped = stopped;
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
        private static Fluid steam() {
            return GTFluids.get("steam");
        }

        private View waterTank() {
            return new View(GTFluids.get("ic2distilledwater"), process.water(), process.tankCapacity());
        }

        @Override
        List<View> views() {
            return List.of(new View(steam(), process.steam(), process.tankCapacity()), waterTank());
        }

        @Override
        boolean accepts(FluidStack fluid) {
            return !stopped && fluid.is(steam());
        }

        @Override
        long add(Fluid fluid, long amount, boolean simulate) {
            long accepted = process.steamAccepted(amount);
            if (!simulate && accepted > 0) {
                process.addSteam(accepted);
                setChanged();
            }
            return accepted;
        }

        @Override
        @Nullable View offered(@Nullable Fluid wanted) {
            View water = waterTank();
            return wanted == null || wanted == water.fluid() ? water : null;
        }

        @Override
        void remove(Fluid fluid, long amount) {
            process.removeWater(amount);
            setChanged();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        LargeSteamTurbineProcess.State state = process.state();
        tag.putLong("energy", state.energy());
        tag.putLong("steam", state.steam());
        tag.putLong("water", state.water());
        tag.putLong("used_steam", state.usedSteam());
        tag.putLong("energy_next_tick", state.energyNextTick());
        tag.putBoolean("stopped", stopped);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stopped = tag.getBoolean("stopped");
        process.restore(new LargeSteamTurbineProcess.State(tag.getLong("energy"), tag.getLong("steam"), tag.getLong("water"),
                tag.getLong("used_steam"), tag.getLong("energy_next_tick"), stopped));
    }
}
