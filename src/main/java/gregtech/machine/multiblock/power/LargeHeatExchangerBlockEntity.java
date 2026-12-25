package gregtech.machine.multiblock.power;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.machine.multiblock.process.ProcessTank;
import gregtech.machine.tank.FittingAccess;
import gregtech.machine.multiblock.MultiblockMainBlockEntity;
import gregtech.machine.multiblock.process.LargeHeatExchangerProcess;
import gregtech.registry.LargePowerMachines;
import gregtech.tool.ToolTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Connects a {@link LargeHeatExchangerProcess} to the world. As in the original, it also works without its parts. */
public final class LargeHeatExchangerBlockEntity extends MultiblockMainBlockEntity implements LargeHeatExchangerProcess.Surroundings<Fluid>, FittingAccess {
    private static final int LAYERS = 2;

    private final LargeHeatExchangerProcess<Fluid> process;
    private final IFluidHandler tanks = new Tanks();
    private final IFluidHandler fittings = new FittingTanks();
    private final Reach<EnergyReceiver> above = new Reach<>(this, GTCapabilities.ENERGY_RECEIVER);
    private final Reach<IFluidHandler> below = new Reach<>(this, Capabilities.FluidHandler.BLOCK);

    public LargeHeatExchangerBlockEntity(BlockPos pos, BlockState state) {
        super(LargePowerMachines.HEAT_EXCHANGER_ENTITY.get(), pos, state);
        process = ((LargeHeatExchangerBlock) state.getBlock()).createProcess();
    }

    public LargeHeatExchangerProcess<Fluid> process() {
        return process;
    }

    @Override
    protected void work(long ticksSinceLoading) {
        if (process.energy() > 0 || !process.hotTank().isEmpty() || !process.coldTank().isEmpty()) setChanged();
        process.tick(this);
    }

    @Override
    public void emitHeat(long amountEach) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (x == 0 && z == 0) continue;
                EnergyReceiver target = above.at(worldPosition.offset(x, LAYERS, z), Direction.DOWN);
                if (target != null) target.insert(EnergyType.HEAT, 1, amountEach, false);
            }
        }
    }

    @Override
    public long pushOut(Fluid fluid, long amount) {
        IFluidHandler target = below.at(worldPosition.below(), Direction.UP);
        return target == null ? 0 : target.fill(MainTanks.stackOf(fluid, amount), FluidAction.EXECUTE);
    }

    void inspect(UseOnContext context) {
        ToolTarget.tell(context, "multiblock.input", MainTanks.View.of(process.hotTank()).describe());
        ToolTarget.tell(context, "multiblock.output", MainTanks.View.of(process.coldTank()).describe());
    }

    public IFluidHandler fluidAccess(@Nullable Direction side) {
        return tanks;
    }

    @Override
    public IFluidHandler partFluids(BlockPos part, @Nullable Direction side) {
        return tanks;
    }

    /** As in the small one, a tap gets the hot fluid back once the cold one is out. */
    @Override
    public IFluidHandler fittingFluids(Direction side) {
        return fittings;
    }

    private class Tanks extends MainTanks {
        @Override
        List<View> views() {
            return List.of(View.of(process.hotTank()), View.of(process.coldTank()));
        }

        @Override
        boolean accepts(FluidStack fluid) {
            return process.accepts(fluid.getFluid());
        }

        @Override
        long add(Fluid fluid, long amount, boolean simulate) {
            if (simulate) return process.hotTank().room(fluid, amount);
            setChanged();
            return process.hotTank().fill(fluid, amount);
        }

        @Override
        @Nullable View offered(@Nullable Fluid wanted) {
            View cold = View.of(process.coldTank());
            return wanted == null || wanted == cold.fluid() ? cold : null;
        }

        @Override
        void remove(Fluid fluid, long amount) {
            process.coldTank().drain(amount);
            setChanged();
        }
    }

    private final class FittingTanks extends Tanks {
        private ProcessTank<Fluid> full() {
            return process.coldTank().isEmpty() ? process.hotTank() : process.coldTank();
        }

        @Override
        @Nullable View offered(@Nullable Fluid wanted) {
            View full = View.of(full());
            return wanted == null || wanted == full.fluid() ? full : null;
        }

        @Override
        void remove(Fluid fluid, long amount) {
            full().drain(amount);
            setChanged();
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        above.forget();
        below.forget();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("energy", process.energy());
        tag.put("hot", MainTanks.save(process.hotTank()));
        tag.put("cold", MainTanks.save(process.coldTank()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        process.load(tag.getLong("energy"));
        MainTanks.load(process.hotTank(), tag.getCompound("hot"));
        MainTanks.load(process.coldTank(), tag.getCompound("cold"));
    }
}
