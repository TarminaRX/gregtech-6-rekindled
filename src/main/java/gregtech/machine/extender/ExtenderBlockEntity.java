package gregtech.machine.extender;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.machine.basic.ItemNeighbour;
import gregtech.registry.GTExtenders;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

/**
 * Leads whatever comes in on one side to the block that this side stands for.
 *
 * <p>It never leads to another extender, so nothing can go round in circles.
 */
public class ExtenderBlockEntity extends BlockEntity implements ItemNeighbour {
    private static final Direction[] SIDES = Direction.values();

    /** What a neighbour offers. Only the server remembers it. */
    private record Behind(BlockCapabilityCache<IItemHandler, @Nullable Direction> items, BlockCapabilityCache<IFluidHandler, @Nullable Direction> fluids,
                          BlockCapabilityCache<EnergyReceiver, @Nullable Direction> energy) {}

    private final Behind[] neighbours = new Behind[SIDES.length];
    /** What each side gets from the others. */
    private final int[] signals = new int[SIDES.length];
    private int comparatorSignal;
    /** The sides through which energy is on its way right now, one bit for each. */
    private int busySides;

    public ExtenderBlockEntity(BlockPos pos, BlockState state) {
        this(GTExtenders.EXTENDER_ENTITY.get(), pos, state);
    }

    protected ExtenderBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    private RelayBlock block() {
        return (RelayBlock) getBlockState().getBlock();
    }

    public final RelayModes modes() {
        return block().modes();
    }

    /** The side that another side leads to, or null if it leads nowhere. */
    public final @Nullable Direction targetOf(@Nullable Direction side) {
        return block().targetOf(getBlockState(), side);
    }

    // Filtering

    /** Whether an item may pass through a side, in either direction. */
    boolean lets(@Nullable Direction side, ItemStack stack) {
        return true;
    }

    boolean lets(@Nullable Direction side, FluidStack fluid) {
        return true;
    }

    // Looking behind it

    /** The block that a side stands for, or null if there is none. */
    final @Nullable BlockEntity blockBehind(@Nullable Direction side) {
        Direction target = targetOf(side);
        if (target == null || !level.isLoaded(worldPosition.relative(target))) return null;
        BlockEntity block = level.getBlockEntity(worldPosition.relative(target));
        return block instanceof ExtenderBlockEntity ? null : block;
    }

    final @Nullable IItemHandler itemsBehind(@Nullable Direction side) {
        Direction target = targetOf(side);
        if (target == null || leadsToExtender(target)) return null;
        return level instanceof ServerLevel ? neighbour(target).items.getCapability() : ask(Capabilities.ItemHandler.BLOCK, target);
    }

    final @Nullable IFluidHandler fluidsBehind(@Nullable Direction side) {
        Direction target = targetOf(side);
        if (target == null || leadsToExtender(target)) return null;
        return level instanceof ServerLevel ? neighbour(target).fluids.getCapability() : ask(Capabilities.FluidHandler.BLOCK, target);
    }

    final @Nullable EnergyReceiver energyBehind(@Nullable Direction side) {
        Direction target = targetOf(side);
        if (target == null || leadsToExtender(target)) return null;
        return level instanceof ServerLevel ? neighbour(target).energy.getCapability() : ask(GTCapabilities.ENERGY_RECEIVER, target);
    }

    private boolean leadsToExtender(Direction target) {
        BlockPos pos = worldPosition.relative(target);
        return !level.isLoaded(pos) || level.getBlockState(pos).getBlock() instanceof RelayBlock;
    }

    private Behind neighbour(Direction target) {
        Behind known = neighbours[target.ordinal()];
        if (known == null) {
            known = new Behind(cache(Capabilities.ItemHandler.BLOCK, target), cache(Capabilities.FluidHandler.BLOCK, target), cache(GTCapabilities.ENERGY_RECEIVER, target));
            neighbours[target.ordinal()] = known;
        }
        return known;
    }

    private <T> BlockCapabilityCache<T, @Nullable Direction> cache(BlockCapability<T, @Nullable Direction> capability, Direction target) {
        return BlockCapabilityCache.create(capability, (ServerLevel) level, worldPosition.relative(target), target.getOpposite());
    }

    private <T> @Nullable T ask(BlockCapability<T, @Nullable Direction> capability, Direction target) {
        return level.getCapability(capability, worldPosition.relative(target), target.getOpposite());
    }

    // What it offers itself

    public final @Nullable IItemHandler items(@Nullable Direction side) {
        return modes().relaysItems() && targetOf(side) != null ? new RelayedItems(this, side) : null;
    }

    public final @Nullable IFluidHandler fluids(@Nullable Direction side) {
        return modes().relaysFluids() && targetOf(side) != null ? new RelayedFluids(this, side) : null;
    }

    public final @Nullable EnergyReceiver energy(@Nullable Direction side) {
        return modes().relaysEverything() && side != null ? new RelayedEnergy(this, side) : null;
    }

    /** Hands on energy. In a loop of wires it would come back here for ever, so whatever comes back is refused. */
    final long relayEnergy(Direction side, EnergyType type, long packetSize, long packets, boolean simulate) {
        int bit = 1 << side.ordinal();
        EnergyReceiver receiver = (busySides & bit) != 0 ? null : energyBehind(side);
        if (receiver == null) return 0;
        busySides |= bit;
        try {
            return receiver.insert(type, packetSize, packets, simulate);
        } finally {
            busySides &= ~bit;
        }
    }

    @Override
    public final void onNeighbourItemsChanged(Direction side) {
        if (modes().relaysItems() && blockBehind(side) instanceof ItemNeighbour behind) behind.onNeighbourItemsChanged(targetOf(side).getOpposite());
    }

    // Redstone

    final int signalAt(Direction side) {
        return signals[side.ordinal()];
    }

    final int comparatorSignal() {
        return comparatorSignal;
    }

    /** Every tick. The front of an extender gets the strongest signal of all other sides, and those get the one at the front. */
    final void relayRedstone() {
        int[] incoming = new int[SIDES.length];
        for (Direction side : SIDES) incoming[side.ordinal()] = level.getSignal(worldPosition.relative(side), side);
        int[] outgoing = new int[SIDES.length];
        for (Direction side : SIDES) for (Direction from : SIDES) {
            if (from != side && targetOf(from) != null && leadsBetween(from, side)) outgoing[side.ordinal()] = Math.max(outgoing[side.ordinal()], incoming[from.ordinal()]);
        }
        int comparator = 0;
        // A comparator of today does not say where it is, so a bridge shows it the strongest of all.
        Direction front = targetOf(null);
        for (Direction side : SIDES) if (front == null || side == front) comparator = Math.max(comparator, comparatorSignalFrom(side));
        if (comparator == comparatorSignal && Arrays.equals(outgoing, signals)) return;
        System.arraycopy(outgoing, 0, signals, 0, outgoing.length);
        comparatorSignal = comparator;
        level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
    }

    private boolean leadsBetween(Direction from, Direction to) {
        Direction front = targetOf(null);
        return front == null ? to == from.getOpposite() : from == front || to == front;
    }

    private int comparatorSignalFrom(Direction side) {
        BlockPos pos = worldPosition.relative(side);
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof RelayBlock) return 0;
        return state.hasAnalogOutputSignal() ? state.getAnalogOutputSignal(level, pos) : level.getSignal(pos, side);
    }
}
