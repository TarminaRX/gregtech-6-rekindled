package gregtech.machine.pipeline;

import gregtech.cover.MachineStatus;
import gregtech.cover.Switchable;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.machine.pipeline.PumpProcess.Spot;
import gregtech.machine.rotation.RecentActivity;
import gregtech.registry.GTPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/** Connects a {@link PumpProcess} to the world. It holds one bucket and goes on when that is gone. */
public final class PumpBlockEntity extends BlockEntity
        implements PumpProcess.Surroundings, EnergyReceiver, IFluidHandler, Switchable, MachineStatus {
    private final PumpProcess process;
    private final RecentActivity activity = new RecentActivity();
    private final Map<Direction, BlockCapabilityCache<IFluidHandler, @Nullable Direction>> neighbours = new EnumMap<>(Direction.class);
    private FluidStack tank = FluidStack.EMPTY;
    private FluidState chosen = Fluids.EMPTY.defaultFluidState();
    private boolean switchedOff;

    public PumpBlockEntity(BlockPos pos, BlockState state) {
        super(GTPipelines.PUMP_ENTITY.get(), pos, state);
        process = new PumpProcess(((PumpBlock) state.getBlock()).input());
    }

    private Direction facing() {
        return getBlockState().getValue(PumpBlock.FACING);
    }

    PumpProcess process() {
        return process;
    }

    void tick() {
        for (Direction side : Direction.values()) {
            if (!tank.isEmpty() && side.getAxis() != facing().getAxis()) giveTo(side);
        }
        if (!tank.isEmpty() || process.energy() > 0) setChanged();
        process.tick(!switchedOff, !activity.isSometimesActive(), this);
        activity.remember(process.isActive());
        BlockState shown = getBlockState().setValue(PumpBlock.ACTIVE, !switchedOff && activity.isSometimesActive());
        if (shown != getBlockState()) level.setBlock(worldPosition, shown, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private void giveTo(Direction side) {
        IFluidHandler target = neighbours.computeIfAbsent(side, key -> BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK,
                (ServerLevel) level, worldPosition.relative(side), side.getOpposite(), () -> !isRemoved(), () -> {})).getCapability();
        if (target != null) tank.shrink(target.fill(tank.copy(), FluidAction.EXECUTE));
        if (tank.isEmpty()) tank = FluidStack.EMPTY;
    }

    // What the process asks for

    @Override
    public Spot front() {
        BlockPos front = worldPosition.relative(facing());
        return new Spot(front.getX(), front.getY(), front.getZ());
    }

    private static BlockPos posOf(Spot spot) {
        return new BlockPos(spot.x(), spot.y(), spot.z());
    }

    @Override
    public int choose() {
        chosen = level.getFluidState(posOf(front()));
        return chosen.isEmpty() ? 0 : WorldFluids.direction(chosen);
    }

    /** What is not loaded stays as it is. */
    @Override
    public boolean isPumped(Spot spot) {
        BlockPos pos = posOf(spot);
        return level.isLoaded(pos) && WorldFluids.areSame(level.getFluidState(pos), chosen);
    }

    @Override
    public int remove(Spot spot) {
        FluidStack taken = WorldFluids.take((ServerLevel) level, posOf(spot));
        if (taken == null) return -1;
        tank = taken;
        setChanged();
        return taken.getAmount();
    }

    @Override
    public boolean isTankFull() {
        return !tank.isEmpty();
    }

    @Override
    public void overcharge() {
        level.playSound(null, worldPosition, SoundEvents.ITEM_BREAK, SoundSource.BLOCKS, 1, 1);
    }

    // Energy

    public @Nullable EnergyReceiver energyReceiver(@Nullable Direction side) {
        return side == null || side == facing().getOpposite() ? this : null;
    }

    @Override
    public long insert(EnergyType type, long packetSize, long packets, boolean simulate) {
        if (type != EnergyType.ROTATION || switchedOff) return 0;
        long used = process.insert(packetSize, packets, simulate, this);
        if (!simulate && used > 0) setChanged();
        return used;
    }

    @Override
    public boolean takes(EnergyType type) {
        return type == EnergyType.ROTATION;
    }

    // Covers

    @Override
    public boolean isSwitchedOn() {
        return !switchedOff;
    }

    @Override
    public void switchOn(boolean on) {
        switchedOff = !on;
        setChanged();
    }

    @Override
    public boolean couldWork() {
        return (activity.isSometimesActive() || tank.isEmpty()) && (process.hasFound() || !level.getFluidState(posOf(front())).isEmpty());
    }

    @Override
    public boolean isWorking() {
        return activity.isSometimesActive() && !chosen.isEmpty();
    }

    @Override
    public boolean hasSucceeded() {
        return false;
    }

    // The tank, which can only be emptied

    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public FluidStack getFluidInTank(int number) {
        return tank;
    }

    @Override
    public int getTankCapacity(int number) {
        return FluidType.BUCKET_VOLUME;
    }

    @Override
    public boolean isFluidValid(int number, FluidStack stack) {
        return false;
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        return 0;
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        return FluidStack.isSameFluidSameComponents(tank, resource) ? drain(resource.getAmount(), action) : FluidStack.EMPTY;
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        FluidStack drained = tank.copyWithAmount(Math.min(maxDrain, tank.getAmount()));
        if (action.execute() && !drained.isEmpty()) {
            tank.shrink(drained.getAmount());
            if (tank.isEmpty()) tank = FluidStack.EMPTY;
            setChanged();
        }
        return drained;
    }

    // Loading and saving

    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        boolean isTurned = state.getValue(PumpBlock.FACING) != facing();
        super.setBlockState(state);
        if (!isTurned) return;
        process.forget();
        chosen = Fluids.EMPTY.defaultFluidState();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        neighbours.clear();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("energy", process.energy());
        tag.put("tank", tank.saveOptional(registries));
        tag.putBoolean("switched_off", switchedOff);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        process.load(tag.getLong("energy"));
        tank = FluidStack.parseOptional(registries, tag.getCompound("tank"));
        switchedOff = tag.getBoolean("switched_off");
    }
}
