package gregtech.machine.rotation;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Connects a {@link ConverterProcess} that runs on rotation to the world. */
public abstract class RotationConverterBlockEntity extends RotatingBlockEntity
        implements ConverterProcess.Surroundings, EnergyReceiver {
    private final ConverterProcess process;
    private final RecentActivity activity = new RecentActivity();

    protected RotationConverterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        process = ((RotationConverterBlock) state.getBlock()).createProcess();
    }

    /** Whether an axle can drive it on this side at the moment. */
    protected abstract boolean isInput(Direction side);

    protected abstract boolean looksActive(RecentActivity activity);

    /** The block state that shows what it does. */
    protected BlockState currentLook() {
        return getBlockState().setValue(RotationConverterBlock.ACTIVE, looksActive(activity));
    }

    public final ConverterProcess process() {
        return process;
    }

    protected final Direction facing() {
        return getBlockState().getValue(ConverterBlock.FACING);
    }

    void tick() {
        if (process.energy() > 0) setChanged();
        process.tick(this);
        activity.remember(process.isActive());
        show(currentLook());
    }

    public final @Nullable EnergyReceiver energyReceiver(@Nullable Direction side) {
        return side != null && isInput(side) ? this : null;
    }

    @Override
    public final long insert(EnergyType type, long packetSize, long packets, boolean simulate) {
        if (type != EnergyType.ROTATION) return 0;
        long used = process.insert(packetSize, packets, simulate, this);
        if (!simulate) setChanged();
        return used;
    }

    @Override
    public final void overcharge() {
        playSound(SoundEvents.ITEM_BREAK);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("energy", process.energy());
        tag.putBoolean("reversed", process.isReversed());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        process.load(tag.getLong("energy"), tag.getBoolean("reversed"));
    }
}
