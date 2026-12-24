package gregtech.machine.electric;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.OverchargeSounds;
import gregtech.machine.rotation.RotatingBlockEntity;
import gregtech.registry.GTElectric;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Connects an {@link ElectricEngineProcess} to the world. */
public final class ElectricEngineBlockEntity extends RotatingBlockEntity implements ElectricEngineProcess.Surroundings, EnergyReceiver {
    private final ElectricEngineProcess process;

    public ElectricEngineBlockEntity(BlockPos pos, BlockState state) {
        super(GTElectric.ENGINE_ENTITY.get(), pos, state);
        process = ((ElectricEngineBlock) state.getBlock()).createProcess();
        process.set(state.getValue(ElectricEngineBlock.SETTING));
    }

    public ElectricEngineProcess process() {
        return process;
    }

    private Direction facing() {
        return getBlockState().getValue(ElectricEngineBlock.FACING);
    }

    void tick() {
        if (process.energy() > 0) setChanged();
        process.tick(this);
    }

    public @Nullable EnergyReceiver energyReceiver(@Nullable Direction side) {
        return side == facing().getOpposite() ? this : null;
    }

    @Override
    public long insert(EnergyType type, long packetSize, long packets, boolean simulate) {
        if (type != EnergyType.ELECTRICITY) return 0;
        // Its next tick remembers to save it. Doing that for every packet would cost more than the wires do.
        return process.insert(packetSize, packets, simulate, this);
    }

    @Override
    public void strike(long strength) {
        neighbours().insert(facing(), EnergyType.PISTON, strength, 1);
    }

    @Override
    public void overcharge() {
        playSound(OverchargeSounds.of(EnergyType.ELECTRICITY));
    }

    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        process.set(state.getValue(ElectricEngineBlock.SETTING));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("energy", process.energy());
        tag.putInt("stroke", process.stroke());
        tag.putBoolean("active", process.isActive());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        process.load(tag.getLong("energy"), tag.getInt("stroke"), tag.getBoolean("active"));
    }
}
