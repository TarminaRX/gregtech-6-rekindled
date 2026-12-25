package gregtech.machine.electric;

import gregtech.cover.Adjustable;
import gregtech.cover.Switchable;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.MachineHazards;
import gregtech.energy.OverchargeSounds;
import gregtech.machine.SwitchableSource;
import gregtech.machine.flux.FluxAccess;
import gregtech.machine.flux.FluxNeighbours;
import gregtech.machine.rotation.RotatingBlockEntity;
import gregtech.registry.GTElectric;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Connects an {@link ElectricEngineProcess} to the world. */
public final class ElectricEngineBlockEntity extends RotatingBlockEntity implements ElectricEngineProcess.Surroundings, EnergyReceiver, Switchable, SwitchableSource, Adjustable {
    /** It has twice as many settings as a selector cover, which can only choose every other one. */
    private static final int STEPS_OF_A_SELECTOR = 2;

    private final EnergyType input;
    private final MachineHazards hazards = new MachineHazards();
    private final ElectricEngineProcess process;
    private final FluxNeighbours fluxNeighbours = new FluxNeighbours(this, neighbours());
    private boolean switchedOff;

    public ElectricEngineBlockEntity(BlockPos pos, BlockState state) {
        super(GTElectric.ENGINE_ENTITY.get(), pos, state);
        input = ((ElectricEngineBlock) state.getBlock()).input();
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
        if (process.isActive()) hazards.check(this, level.getGameTime(), List.of(input, EnergyType.PISTON), MachineHazards.Proofing.NONE);
    }

    public @Nullable EnergyReceiver energyReceiver(@Nullable Direction side) {
        return side == facing().getOpposite() ? this : null;
    }

    @Override
    public long insert(EnergyType type, long packetSize, long packets, boolean simulate) {
        if (type != input || switchedOff) return 0;
        if (type == EnergyType.FLUX) return process.insertFlux(Math.abs(packetSize), packets, simulate);
        // Its next tick remembers to save it. Doing that for every packet would cost more than the wires do.
        return process.insert(packetSize, packets, simulate, this);
    }

    @Override
    public boolean takes(EnergyType type) {
        return type == input;
    }

    /** For other mods, or null if this side has nothing to do with flux. */
    public @Nullable IEnergyStorage fluxAccess(@Nullable Direction side) {
        EnergyReceiver receiver = input == EnergyType.FLUX ? energyReceiver(side) : null;
        return receiver == null ? null : new FluxAccess(receiver, process::energy, process.input().maximum());
    }

    @Override
    public boolean isSwitchedOn() {
        return !switchedOff;
    }

    /** One that is off takes nothing, but still uses up what it has. */
    @Override
    public void switchOn(boolean on) {
        switchedOff = !on;
        setChanged();
    }

    @Override
    public boolean gives(EnergyType type, Direction side) {
        return type == EnergyType.PISTON && side == facing();
    }

    @Override
    public void followMachine(boolean on) {
        if (on != isSwitchedOn()) switchOn(on);
    }

    @Override
    public void adjust(int setting) {
        BlockState adjusted = getBlockState().setValue(ElectricEngineBlock.SETTING, setting * STEPS_OF_A_SELECTOR + 1);
        if (adjusted != getBlockState()) level.setBlockAndUpdate(worldPosition, adjusted);
    }

    @Override
    public int setting() {
        return getBlockState().getValue(ElectricEngineBlock.SETTING) / STEPS_OF_A_SELECTOR;
    }

    @Override
    public void strike(long strength) {
        fluxNeighbours.insert(facing(), EnergyType.PISTON, strength, 1);
    }

    @Override
    public void overcharge() {
        playSound(OverchargeSounds.of(input));
        // Only how much it stands is known here, which is less than what came.
        MachineHazards.overcharge(level, worldPosition, process.input().maximum() + 1, input);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        process.set(state.getValue(ElectricEngineBlock.SETTING));
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        fluxNeighbours.forget();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("energy", process.energy());
        tag.putInt("stroke", process.stroke());
        tag.putBoolean("active", process.isActive());
        tag.putBoolean("switched_off", switchedOff);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        process.load(tag.getLong("energy"), tag.getInt("stroke"), tag.getBoolean("active"));
        switchedOff = tag.getBoolean("switched_off");
    }
}
