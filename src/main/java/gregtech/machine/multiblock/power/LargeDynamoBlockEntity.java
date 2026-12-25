package gregtech.machine.multiblock.power;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.machine.multiblock.process.LargeDynamoProcess;
import gregtech.registry.LargePowerMachines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Connects a {@link LargeDynamoProcess} to the world. */
public final class LargeDynamoBlockEntity extends LargeConverterBlockEntity implements EnergyReceiver {
    private final LargeDynamoProcess process;

    public LargeDynamoBlockEntity(BlockPos pos, BlockState state) {
        super(LargePowerMachines.DYNAMO_ENTITY.get(), pos, state, EnergyType.ELECTRICITY);
        process = ((LargeDynamoBlock) state.getBlock()).createProcess();
    }

    public LargeDynamoProcess process() {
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
        return process.energy() > 0;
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

    /** Only the front takes rotation, also while the machine is not complete. */
    public @Nullable EnergyReceiver energyReceiver(@Nullable Direction side) {
        return side == facing() ? this : null;
    }

    @Override
    public long insert(EnergyType type, long packetSize, long packets, boolean simulate) {
        return type == EnergyType.ROTATION ? process.insert(packetSize, packets, simulate, this) : 0;
    }

    /** An axle stays connected while it is switched off. */
    @Override
    public boolean takes(EnergyType type) {
        return type == EnergyType.ROTATION;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("energy", process.energy());
        tag.putBoolean("stopped", process.isStopped());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        process.load(tag.getLong("energy"), tag.getBoolean("stopped"));
    }
}
