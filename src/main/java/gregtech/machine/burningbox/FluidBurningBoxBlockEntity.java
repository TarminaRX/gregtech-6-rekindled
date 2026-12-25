package gregtech.machine.burningbox;

import gregtech.cover.MachineStatus;
import gregtech.cover.Switchable;
import gregtech.energy.EnergyType;
import gregtech.machine.SwitchableSource;
import gregtech.machine.fuel.Fuels;
import gregtech.machine.fuel.TankAccess;
import gregtech.machine.tank.FittingAccess;
import gregtech.registry.GTBurners;
import gregtech.registry.GTFluids;
import gregtech.tool.Plungeable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Connects a {@link FluidBurnerProcess} to the world. */
public class FluidBurningBoxBlockEntity extends BlockEntity implements MachineStatus, FittingAccess, Plungeable {
    private final FluidBurningBoxBlock block;
    private final FluidBurnerProcess<Fluid> process;
    private final IFluidHandler pipes;
    private final IFluidHandler fittings;

    private FluidBurningBoxBlockEntity(BlockPos pos, BlockState state) {
        super(GTBurners.FLUID_BURNING_BOX_ENTITY.get(), pos, state);
        block = (FluidBurningBoxBlock) state.getBlock();
        process = new FluidBurnerProcess<>(block.rate(), block.efficiency(), Fuels.BURN);
        if (state.getValue(BurningBoxBlock.LIT)) process.light();
        pipes = new TankAccess(List.of(process.tank()), this::accepts, () -> process.isHot() ? null : process.tank(), this::setChanged);
        // A tap works even while it burns. There is no place for a funnel.
        fittings = new TankAccess(List.of(process.tank()), fluid -> false, process::tank, this::setChanged);
    }

    /** Only covers for those that burn gas can put the fire out. */
    public static FluidBurningBoxBlockEntity create(BlockPos pos, BlockState state) {
        return ((FluidBurningBoxBlock) state.getBlock()).isForGas() ? new ForGas(pos, state) : new FluidBurningBoxBlockEntity(pos, state);
    }

    private static final class ForGas extends FluidBurningBoxBlockEntity implements Switchable, SwitchableSource {
        ForGas(BlockPos pos, BlockState state) {
            super(pos, state);
        }

        @Override
        public boolean isSwitchedOn() {
            return process().isBurning();
        }

        /** It takes a lighter to switch it on. */
        @Override
        public void switchOn(boolean on) {
            if (on || !process().isBurning()) return;
            process().extinguish();
            setChanged();
            showFire();
        }

        @Override
        public boolean gives(EnergyType type, Direction side) {
            return type == EnergyType.HEAT && side == Direction.UP;
        }

        @Override
        public void followMachine(boolean on) {
            switchOn(on);
        }
    }

    FluidBurnerProcess<Fluid> process() {
        return process;
    }

    /** Heat that is left from the fuel burnt so far. */
    public long storedEnergy() {
        return process.energy();
    }

    /** What is in its tank. */
    public FluidStack fuel() {
        return TankAccess.stackOf(process.tank());
    }

    private boolean accepts(FluidStack fluid) {
        return process.accepts(fluid.getFluid()) && GTFluids.isGas(fluid) == block.isForGas();
    }

    private BoxFire fire() {
        return new BoxFire(level, worldPosition, block, getBlockState().getValue(BurningBoxBlock.FACING));
    }

    void tick() {
        if (process.isHot()) setChanged();
        process.tick(fire());
        showFire();
    }

    final void showFire() {
        BlockState state = getBlockState().setValue(BurningBoxBlock.LIT, process.isBurning());
        if (state != getBlockState()) level.setBlock(worldPosition, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /** Lighters and extinguishers only change the block state. */
    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        boolean isLit = state.getValue(BurningBoxBlock.LIT);
        if (isLit == process.isBurning()) return;
        if (isLit) process.light();
        else process.extinguish();
    }

    public IFluidHandler fluidAccess(@Nullable Direction side) {
        return pipes;
    }

    @Override
    public IFluidHandler fittingFluids(Direction side) {
        return fittings;
    }

    @Override
    public long plunge() {
        return process.tank().empty();
    }

    @Override
    public boolean couldWork() {
        return process.isBurning() || !process.tank().isEmpty() && fire().hasAir();
    }

    @Override
    public boolean isWorking() {
        return process.isBurning();
    }

    @Override
    public boolean hasSucceeded() {
        return false;
    }

    @Override
    public int answers() {
        return 3;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("energy", process.energy());
        tag.putBoolean("burning", process.isBurning());
        tag.putInt("glowing", process.glowing());
        tag.put("tank", TankAccess.save(process.tank()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        process.load(tag.getLong("energy"), tag.getBoolean("burning"), tag.getInt("glowing"));
        TankAccess.load(process.tank(), tag.getCompound("tank"));
    }
}
