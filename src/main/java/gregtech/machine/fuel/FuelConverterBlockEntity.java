package gregtech.machine.fuel;

import gregtech.cover.MachineStatus;
import gregtech.machine.rotation.RotatingBlockEntity;
import gregtech.machine.tank.FittingAccess;
import gregtech.tool.Plungeable;
import gregtech.tool.ToolTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Connects a {@link FuelConverterProcess} to the world. */
public abstract class FuelConverterBlockEntity<P extends FuelConverterProcess<Fluid>> extends RotatingBlockEntity
        implements FuelConverterProcess.Surroundings<Fluid>, MachineStatus, FittingAccess, Plungeable {
    /** Whether it worked in the last seconds. */
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    private final P process;
    private final IFluidHandler pipes;
    private final IFluidHandler fittings;

    protected FuelConverterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, P process) {
        super(type, pos, state);
        this.process = process;
        List<FuelTank<Fluid>> tanks = List.of(process.input(), process.output());
        pipes = new TankAccess(tanks, this::accepts, process::output, this::setChanged);
        // A tap gets the fuel back once everything else is out.
        fittings = new TankAccess(tanks, this::accepts, this::fullTank, this::setChanged);
    }

    /** Where used fluids come out. */
    protected abstract Direction outlet();

    public final P process() {
        return process;
    }

    private boolean accepts(FluidStack fluid) {
        return process.accepts(fluid.getFluid());
    }

    private FuelTank<Fluid> fullTank() {
        return process.output().isEmpty() ? process.input() : process.output();
    }

    final void tick() {
        if (process.energy() > 0 || !process.input().isEmpty() || !process.output().isEmpty()) setChanged();
        process.tick(this);
        show(getBlockState().setValue(ACTIVE, process.looksActive()));
    }

    @Override
    public final long pushOut(Fluid fluid, long amount) {
        Direction side = outlet();
        IFluidHandler target = level.getCapability(Capabilities.FluidHandler.BLOCK, worldPosition.relative(side), side.getOpposite());
        return target == null ? 0 : target.fill(TankAccess.stackOf(fluid, amount), FluidAction.EXECUTE);
    }

    final long inspect(UseOnContext context) {
        ToolTarget.tell(context, "multiblock.input", TankAccess.describe(process.input()));
        ToolTarget.tell(context, "multiblock.output", TankAccess.describe(process.output()));
        return ToolTarget.LOOKING;
    }

    public final IFluidHandler fluidAccess(@Nullable Direction side) {
        return pipes;
    }

    @Override
    public final IFluidHandler fittingFluids(Direction side) {
        return fittings;
    }

    @Override
    public final long plunge() {
        return fullTank().empty();
    }

    @Override
    public final boolean isWorking() {
        return process.isActive();
    }

    @Override
    public final boolean hasSucceeded() {
        return false;
    }

    @Override
    public final int answers() {
        return 3;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("energy", process.energy());
        tag.put("input", TankAccess.save(process.input()));
        tag.put("output", TankAccess.save(process.output()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        process.load(tag.getLong("energy"));
        TankAccess.load(process.input(), tag.getCompound("input"));
        TankAccess.load(process.output(), tag.getCompound("output"));
    }
}
