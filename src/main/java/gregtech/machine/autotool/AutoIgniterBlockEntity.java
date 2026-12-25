package gregtech.machine.autotool;

import gregtech.cover.Switchable;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.OverchargeSounds;
import gregtech.registry.GTBurners;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Connects an {@link AutoIgniterProcess} to the world. */
public final class AutoIgniterBlockEntity extends BlockEntity implements EnergyReceiver, Switchable {
    private final AutoIgniterProcess process;

    public AutoIgniterBlockEntity(BlockPos pos, BlockState state) {
        super(GTBurners.AUTOMATIC_IGNITER_ENTITY.get(), pos, state);
        process = new AutoIgniterProcess(((AutoIgniterBlock) state.getBlock()).input());
    }

    AutoIgniterProcess process() {
        return process;
    }

    void tick() {
        process.tick(this::ignite);
    }

    private void ignite() {
        setChanged();
        Direction facing = getBlockState().getValue(AutoToolBlock.FACING);
        if (Ignition.light(level, worldPosition.relative(facing), facing.getOpposite())) playSound(SoundEvents.FLINTANDSTEEL_USE);
    }

    private void playSound(SoundEvent sound) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 1, 1);
    }

    public @Nullable EnergyReceiver energyReceiver(@Nullable Direction side) {
        return side != null && side != getBlockState().getValue(AutoToolBlock.FACING) ? this : null;
    }

    @Override
    public long insert(EnergyType type, long packetSize, long packets, boolean simulate) {
        if (type != EnergyType.ELECTRICITY) return 0;
        long used = process.insert(packetSize, packets, simulate, () -> playSound(OverchargeSounds.of(EnergyType.ELECTRICITY)));
        if (!simulate) setChanged();
        return used;
    }

    /** Wires stay connected while it is switched off. */
    @Override
    public boolean takes(EnergyType type) {
        return type == EnergyType.ELECTRICITY;
    }

    @Override
    public boolean isSwitchedOn() {
        return !process.isStopped();
    }

    @Override
    public void switchOn(boolean on) {
        if (on == isSwitchedOn()) return;
        process.setStopped(!on);
        setChanged();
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
