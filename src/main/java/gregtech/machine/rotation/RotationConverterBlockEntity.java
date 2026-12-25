package gregtech.machine.rotation;

import gregtech.cover.Switchable;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.MachineHazards;
import gregtech.machine.SwitchableSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Connects a {@link ConverterProcess} that runs on rotation to the world. */
public abstract class RotationConverterBlockEntity extends RotatingBlockEntity
        implements ConverterProcess.Surroundings, EnergyReceiver, Switchable, SwitchableSource {
    private final ConverterProcess process;
    private final RecentActivity activity = new RecentActivity();
    private final MachineHazards hazards = new MachineHazards();
    private boolean switchedOff;

    protected RotationConverterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        process = ((RotationConverterBlock) state.getBlock()).createProcess();
    }

    /** Whether an axle can drive it on this side at the moment. */
    protected abstract boolean isInput(Direction side);

    protected abstract boolean looksActive(RecentActivity activity);

    /** Where its energy comes out. All of them waste what nobody takes, so they listen to the machine there. */
    protected abstract boolean isOutput(Direction side);

    protected abstract EnergyType output();

    /** The block state that shows what it does. One that is switched off looks like it at once. */
    protected BlockState currentLook() {
        return getBlockState().setValue(RotationConverterBlock.ACTIVE, !switchedOff && looksActive(activity));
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
        if (process.isActive()) hazards.check(this, level.getGameTime(), List.of(EnergyType.ROTATION, output()), MachineHazards.Proofing.NONE);
    }

    public final @Nullable EnergyReceiver energyReceiver(@Nullable Direction side) {
        return side != null && isInput(side) ? this : null;
    }

    @Override
    public final long insert(EnergyType type, long packetSize, long packets, boolean simulate) {
        if (type != EnergyType.ROTATION || switchedOff) return 0;
        long used = process.insert(packetSize, packets, simulate, this);
        if (!simulate) setChanged();
        return used;
    }

    /** Axles stay connected while it is switched off. */
    @Override
    public final boolean takes(EnergyType type) {
        return type == EnergyType.ROTATION;
    }

    @Override
    public final boolean isSwitchedOn() {
        return !switchedOff;
    }

    /** One that is off takes nothing, but still gets rid of what it has. */
    @Override
    public final void switchOn(boolean on) {
        if (on == isSwitchedOn()) return;
        switchedOff = !on;
        setChanged();
    }

    @Override
    public final boolean gives(EnergyType type, Direction side) {
        return type == output() && isOutput(side);
    }

    @Override
    public final void followMachine(boolean on) {
        switchOn(on);
    }

    @Override
    public final void overcharge() {
        playSound(SoundEvents.ITEM_BREAK);
        // Only how much it stands is known here, which is less than what came.
        MachineHazards.overcharge(level, worldPosition, process.input().maximum() + 1, EnergyType.ROTATION);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("energy", process.energy());
        tag.putBoolean("reversed", process.isReversed());
        tag.putBoolean("switched_off", switchedOff);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        process.load(tag.getLong("energy"), tag.getBoolean("reversed"));
        switchedOff = tag.getBoolean("switched_off");
    }
}
