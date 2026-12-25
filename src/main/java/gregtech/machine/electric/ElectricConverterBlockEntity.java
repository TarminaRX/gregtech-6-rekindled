package gregtech.machine.electric;

import gregtech.cover.Adjustable;
import gregtech.cover.Switchable;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.MachineHazards;
import gregtech.energy.OverchargeSounds;
import gregtech.machine.SwitchableSource;
import gregtech.machine.electric.ElectricConverterBlock.Outlet;
import gregtech.machine.flux.FluxAccess;
import gregtech.machine.flux.FluxExchange;
import gregtech.machine.flux.FluxNeighbours;
import gregtech.machine.rotation.ConverterBlock;
import gregtech.machine.rotation.ConverterProcess;
import gregtech.machine.rotation.RecentActivity;
import gregtech.machine.rotation.RotatingBlockEntity;
import gregtech.registry.GTElectric;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

import java.util.stream.Stream;

/** Connects a {@link ConverterProcess} that takes or gives electricity or flux to the world. */
public final class ElectricConverterBlockEntity extends RotatingBlockEntity implements ConverterProcess.Surroundings, EnergyReceiver, Switchable, SwitchableSource, Adjustable {
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final RecentActivity NO_ACTIVITY = new RecentActivity();

    private final ElectricConverterBlock block;
    private final ConverterProcess process;
    private final RecentActivity activity = new RecentActivity();
    private final MachineHazards hazards = new MachineHazards();
    /** Only motors can be told in which direction to turn. */
    private boolean counterclockwise;
    private boolean switchedOff;
    private int setting;
    private final FluxNeighbours fluxNeighbours = new FluxNeighbours(this, neighbours());

    public ElectricConverterBlockEntity(BlockPos pos, BlockState state) {
        super(GTElectric.CONVERTER_ENTITY.get(), pos, state);
        block = (ElectricConverterBlock) state.getBlock();
        process = block.createProcess();
    }

    public ConverterProcess process() {
        return process;
    }

    boolean isCounterclockwise() {
        return counterclockwise;
    }

    private Direction facing() {
        return getBlockState().getValue(ConverterBlock.FACING);
    }

    void tick() {
        if (process.energy() > 0) setChanged();
        process.tick(this);
        activity.remember(process.isActive());
        // One that is switched off looks like it at once.
        show(block.show(getBlockState(), switchedOff ? NO_ACTIVITY : activity, this));
        if (process.isActive()) hazards.check(this, level.getGameTime(), Stream.concat(Stream.of(block.input()),
                block.outlets().stream().map(ElectricConverterBlock.Outlet::type)).toList(), MachineHazards.Proofing.NONE);
    }

    /** As in the original, a transformer that is reversed swaps its sides and stays one. */
    private boolean isInput(Direction side) {
        Sides sides = process.isReversed() ? block.outlets().getFirst().sides() : block.kind().input();
        return sides.contains(facing(), side);
    }

    public @Nullable EnergyReceiver energyReceiver(@Nullable Direction side) {
        return side != null && isInput(side) ? this : null;
    }

    @Override
    public long insert(EnergyType type, long packetSize, long packets, boolean simulate) {
        if (type != block.input() || switchedOff) return 0;
        if (type == EnergyType.FLUX) return insertFlux(Math.abs(packetSize), packets, simulate);
        // Its next tick remembers to save it. Doing that for every packet would cost more than the wires do.
        return process.insert(packetSize, packets, simulate, this);
    }

    /** Flux has no packets that could be too weak. */
    private long insertFlux(long size, long packets, boolean simulate) {
        long used = FluxExchange.accepted(process.energy(), process.input().maximum(), size, packets);
        if (!simulate && used > 0) process.load(process.energy() + used * size, process.isReversed());
        return used;
    }

    @Override
    public boolean takes(EnergyType type) {
        return type == block.input();
    }

    /** For other mods, or null if this side has nothing to do with flux. */
    public @Nullable IEnergyStorage fluxAccess(@Nullable Direction side) {
        if (side == null || !block.usesFlux(getBlockState(), side)) return null;
        return new FluxAccess(energyReceiver(side), process::energy, process.input().maximum());
    }

    @Override
    public boolean isAdjustable() {
        return block.kind().isAdjustable();
    }

    /** A selector cover says how many sixteenths of its maximum it should not give. */
    @Override
    public void adjust(int setting) {
        if (this.setting == setting || !isAdjustable()) return;
        this.setting = setting;
        process.limit(setting);
        setChanged();
    }

    @Override
    public int setting() {
        return setting;
    }

    @Override
    public boolean isSwitchedOn() {
        return !switchedOff;
    }

    /** One that is off takes nothing, but still gets rid of what it has. */
    @Override
    public void switchOn(boolean on) {
        switchedOff = !on;
        setChanged();
    }

    @Override
    public boolean gives(EnergyType type, Direction side) {
        for (Outlet outlet : block.outlets()) {
            Sides sides = process.isReversed() ? block.kind().input() : outlet.sides();
            if (outlet.type() == type && sides.contains(facing(), side)) return true;
        }
        return false;
    }

    /** One that saves its energy, such as a transformer, does not listen to machines. */
    @Override
    public void followMachine(boolean on) {
        if (process.wastesEnergy() && on != isSwitchedOn()) switchOn(on);
    }

    @Override
    public long emit(long size, long packets) {
        long used = 0;
        for (Outlet outlet : block.outlets()) {
            Sides sides = process.isReversed() ? block.kind().input() : outlet.sides();
            used += emit(sides, outlet.type(), signOf(outlet) * size, packets);
        }
        return used;
    }

    /** All sides together get these packets, and the first ones that take them win. */
    private long emit(Sides sides, EnergyType type, long size, long packets) {
        long used = 0;
        for (Direction side : DIRECTIONS) {
            if (used >= packets) break;
            if (sides.contains(facing(), side)) used += fluxNeighbours.insert(side, type, size, packets - used);
        }
        return used;
    }

    private int signOf(Outlet outlet) {
        // The poles of a magnet stay where they are.
        if (block.kind().isMagnet()) return outlet == block.outlets().getFirst() ? 1 : -1;
        boolean isTurnedAround = process.isNegative() && block.input().hasDirection() && outlet.type().hasDirection();
        return isTurnedAround == counterclockwise ? 1 : -1;
    }

    @Override
    public void overcharge() {
        playSound(OverchargeSounds.of(block.input()));
        // Only how much it stands is known here, which is less than what came.
        MachineHazards.overcharge(level, worldPosition, process.input().maximum() + 1, block.input());
    }

    /** What is inside is lost, as in all machines that change their direction. */
    void changeDirection() {
        counterclockwise = !counterclockwise;
        process.clear();
        setChanged();
    }

    void reverse() {
        process.reverse();
        setChanged();
        // Wires have to use the other sides now.
        level.invalidateCapabilities(worldPosition);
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
        tag.putBoolean("reversed", process.isReversed());
        tag.putBoolean("stuck", process.isStuck());
        tag.putBoolean("counterclockwise", counterclockwise);
        tag.putBoolean("switched_off", switchedOff);
        if (setting != 0) tag.putInt("setting", setting);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        process.load(tag.getLong("energy"), tag.getBoolean("reversed"));
        process.loadStuck(tag.getBoolean("stuck"));
        counterclockwise = tag.getBoolean("counterclockwise");
        switchedOff = tag.getBoolean("switched_off");
        setting = tag.getInt("setting");
        process.limit(setting);
    }
}
