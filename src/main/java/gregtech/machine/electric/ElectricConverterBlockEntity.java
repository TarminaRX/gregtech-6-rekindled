package gregtech.machine.electric;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.OverchargeSounds;
import gregtech.machine.electric.ElectricConverterBlock.Outlet;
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
import org.jetbrains.annotations.Nullable;

/** Connects a {@link ConverterProcess} that takes or gives electricity to the world. */
public final class ElectricConverterBlockEntity extends RotatingBlockEntity implements ConverterProcess.Surroundings, EnergyReceiver {
    private static final Direction[] DIRECTIONS = Direction.values();

    private final ElectricConverterBlock block;
    private final ConverterProcess process;
    private final RecentActivity activity = new RecentActivity();
    /** Only motors can be told in which direction to turn. */
    private boolean counterclockwise;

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
        show(block.show(getBlockState(), activity, this));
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
        if (type != block.input()) return 0;
        // Its next tick remembers to save it. Doing that for every packet would cost more than the wires do.
        return process.insert(packetSize, packets, simulate, this);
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
            if (sides.contains(facing(), side)) used += neighbours().insert(side, type, size, packets - used);
        }
        return used;
    }

    private int signOf(Outlet outlet) {
        // The poles of a magnet stay where they are.
        if (block.kind() == ConverterKind.MAGNET) return outlet == block.outlets().getFirst() ? 1 : -1;
        boolean isTurnedAround = process.isNegative() && block.input().hasDirection() && outlet.type().hasDirection();
        return isTurnedAround == counterclockwise ? 1 : -1;
    }

    @Override
    public void overcharge() {
        playSound(OverchargeSounds.of(block.input()));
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
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("energy", process.energy());
        tag.putBoolean("reversed", process.isReversed());
        tag.putBoolean("stuck", process.isStuck());
        tag.putBoolean("counterclockwise", counterclockwise);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        process.load(tag.getLong("energy"), tag.getBoolean("reversed"));
        process.loadStuck(tag.getBoolean("stuck"));
        counterclockwise = tag.getBoolean("counterclockwise");
    }
}
