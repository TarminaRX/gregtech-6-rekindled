package gregtech.machine.rotation;

import gregtech.cover.Switchable;
import gregtech.energy.EnergyType;
import gregtech.machine.SwitchableSource;
import gregtech.machine.steam.Exhaust;
import gregtech.machine.steam.InputOnlyTanks;
import gregtech.registry.GTFluids;
import gregtech.registry.GTRotation;
import gregtech.tool.Plungeable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

/** Connects a {@link SteamTurbineProcess} to the world. */
public final class SteamTurbineBlockEntity extends RotatingBlockEntity implements SteamTurbineProcess.Surroundings, Plungeable, Switchable, SwitchableSource {
    private final SteamTurbineProcess process;
    private final RecentActivity activity = new RecentActivity();
    private boolean switchedOff;
    private final IFluidHandler inlet = new Tank(true);
    private final IFluidHandler closedSide = new Tank(false);

    public SteamTurbineBlockEntity(BlockPos pos, BlockState state) {
        super(GTRotation.STEAM_TURBINE_ENTITY.get(), pos, state);
        process = ((SteamTurbineBlock) state.getBlock()).createProcess();
    }

    public SteamTurbineProcess process() {
        return process;
    }

    private Direction facing() {
        return getBlockState().getValue(ConverterBlock.FACING);
    }

    void tick() {
        if (process.steam() > 0 || process.energy() > 0 || process.energyNextTick() > 0) setChanged();
        process.tick(this);
        activity.remember(process.isActive());
        show(getBlockState().setValue(SteamTurbineBlock.MOTION,
                !switchedOff && activity.isSometimesActive() ? TurbineMotion.of(process) : TurbineMotion.STILL));
    }

    @Override
    public boolean isSwitchedOn() {
        return !switchedOff;
    }

    /** One that is off takes no steam, but still uses up what it has. */
    @Override
    public void switchOn(boolean on) {
        if (on == isSwitchedOn()) return;
        switchedOff = !on;
        setChanged();
    }

    @Override
    public boolean gives(EnergyType type, Direction side) {
        return type == EnergyType.ROTATION && side == facing();
    }

    @Override
    public void followMachine(boolean on) {
        switchOn(on);
    }

    void changeDirection() {
        process.changeDirection();
        setChanged();
    }

    @Override
    public long plunge() {
        return process.letSteamOut();
    }

    @Override
    public long emit(long size, long packets) {
        return neighbours().insert(facing(), EnergyType.ROTATION, process.isCounterclockwise() ? -size : size, packets);
    }

    @Override
    public void overcharge() {
        playSound(SoundEvents.ITEM_BREAK);
    }

    @Override
    public void exhaust(long distilledWater) {
        Exhaust.release(level, worldPosition, facing(), distilledWater);
    }

    /** Steam only goes in from behind. A pipe can touch the sides, but not the shaft. */
    public @Nullable IFluidHandler fluidAccess(@Nullable Direction side) {
        if (side == facing()) return null;
        return side == facing().getOpposite() ? inlet : closedSide;
    }

    private final class Tank extends InputOnlyTanks {
        private final boolean isInlet;

        Tank(boolean isInlet) {
            this.isInlet = isInlet;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return process.steam() == 0 ? FluidStack.EMPTY : new FluidStack(GTFluids.get("steam"), (int) process.steam());
        }

        @Override
        public int getTankCapacity(int tank) {
            return (int) process.steamCapacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return isInlet && stack.is(GTFluids.get("steam"));
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (switchedOff || !isFluidValid(0, resource)) return 0;
            int accepted = (int) process.steamAccepted(resource.getAmount());
            if (action.execute() && accepted > 0) {
                process.addSteam(accepted);
                setChanged();
            }
            return accepted;
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("energy", process.energy());
        tag.putLong("steam", process.steam());
        tag.putLong("used_steam", process.usedSteam());
        tag.putLong("energy_next_tick", process.energyNextTick());
        tag.putBoolean("counterclockwise", process.isCounterclockwise());
        tag.putBoolean("switched_off", switchedOff);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        process.load(tag.getLong("energy"), tag.getLong("steam"), tag.getLong("used_steam"),
                tag.getLong("energy_next_tick"), tag.getBoolean("counterclockwise"));
        switchedOff = tag.getBoolean("switched_off");
    }
}
