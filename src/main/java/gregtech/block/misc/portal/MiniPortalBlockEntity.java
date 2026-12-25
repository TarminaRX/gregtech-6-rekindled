package gregtech.block.misc.portal;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.GTCapabilities;
import gregtech.machine.extender.RelayBlock;
import gregtech.registry.GTMiscBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import java.util.stream.IntStream;

/**
 * Stands for the block behind the portal at the other end: what goes in on the west side comes out on the east side there.
 *
 * <p>Both ends have to be loaded. It never leads to another portal or an extender, so nothing can go round in circles.
 */
public final class MiniPortalBlockEntity extends BlockEntity {
    private static final Direction[] SIDES = Direction.values();
    private static final int TICKS_BETWEEN_SEARCHES = 100;
    /** How long a signal stays when the other end has gone quiet. */
    private static final int PATIENCE = 20;
    private static final int NOTHING = -1;

    /** All that are loaded and open, on every server that runs in this process. */
    private static final List<MiniPortalBlockEntity> OPEN = new CopyOnWriteArrayList<>();

    /** A signal for each side that comes from other ends. */
    private static final class Signals {
        private final int[] shown = new int[SIDES.length];
        private final int[] heard = new int[SIDES.length];
        private final int[] silence = new int[SIDES.length];

        void hear(Direction side, int signal) {
            heard[side.ordinal()] = Math.max(heard[side.ordinal()], signal);
        }

        /** @return whether one of them has changed */
        boolean update() {
            int[] before = shown.clone();
            for (int side = 0; side < SIDES.length; side++) {
                if (heard[side] != NOTHING) {
                    shown[side] = heard[side];
                    heard[side] = NOTHING;
                    silence[side] = 0;
                } else if (silence[side] >= PATIENCE) {
                    shown[side] = 0;
                } else {
                    silence[side]++;
                }
            }
            return !Arrays.equals(before, shown);
        }

        boolean clear() {
            boolean changes = IntStream.of(shown).anyMatch(signal -> signal != 0);
            Arrays.fill(shown, 0);
            Arrays.fill(heard, NOTHING);
            return changes;
        }
    }

    private final Signals redstone = new Signals();
    private final Signals comparator = new Signals();
    private @Nullable MiniPortalBlockEntity target;
    private int ticks;
    /** The sides through which energy is on its way right now, one bit for each. */
    private int busySides;

    public MiniPortalBlockEntity(BlockPos pos, BlockState state) {
        super(GTMiscBlocks.MINI_PORTAL_ENTITY.get(), pos, state);
        redstone.clear();
        comparator.clear();
    }

    PortalKind kind() {
        return ((MiniPortalBlock) getBlockState().getBlock()).kind();
    }

    boolean isOpen() {
        return getBlockState().getValue(MiniPortalBlock.ACTIVE);
    }

    @Nullable MiniPortalBlockEntity target() {
        return target != null && !target.isRemoved() ? target : null;
    }

    // Finding the other end

    /** Opens or closes it. It stays shut in dimensions that it does not know. */
    void setOpen(boolean open) {
        boolean opens = open && kind().worksIn(level.dimension());
        if (opens != isOpen()) level.setBlock(worldPosition, getBlockState().setValue(MiniPortalBlock.ACTIVE, opens), Block.UPDATE_ALL);
        if (opens) join(); else leave();
        level.invalidateCapabilities(worldPosition);
    }

    private void join() {
        if (!OPEN.contains(this)) OPEN.add(this);
        // The new one may be closer to those that are there already.
        for (MiniPortalBlockEntity portal : OPEN) if (portal.belongsTo(this)) portal.findTarget();
    }

    private void leave() {
        target = null;
        redstone.clear();
        comparator.clear();
        if (!OPEN.remove(this)) return;
        for (MiniPortalBlockEntity portal : OPEN) if (portal.target == this) portal.findTarget();
    }

    private boolean belongsTo(MiniPortalBlockEntity other) {
        return kind() == other.kind() && level.getServer() == other.level.getServer();
    }

    private void findTarget() {
        MiniPortalBlockEntity closest = null;
        long shortest = Long.MAX_VALUE;
        for (MiniPortalBlockEntity portal : OPEN) {
            if (portal == this || portal.isRemoved() || !portal.belongsTo(this)) continue;
            long distance = kind().distance(level.dimension(), worldPosition, portal.level.dimension(), portal.worldPosition);
            if (distance < 0 || distance > shortest || distance == shortest && heightDifference(portal) >= heightDifference(closest)) continue;
            shortest = distance;
            closest = portal;
        }
        if (closest == target) return;
        target = closest;
        level.invalidateCapabilities(worldPosition);
    }

    private int heightDifference(MiniPortalBlockEntity other) {
        return Math.abs(other.worldPosition.getY() - worldPosition.getY());
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!level.isClientSide && isOpen()) join();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && !level.isClientSide) leave();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (!level.isClientSide) leave();
    }

    // Redstone

    void tick() {
        boolean isOpen = isOpen();
        if (isOpen && (target == null ? ++ticks % TICKS_BETWEEN_SEARCHES == 0 : target.isRemoved())) findTarget();
        // Not the short version, because both have to be asked.
        if (isOpen ? redstone.update() | comparator.update() : redstone.clear() | comparator.clear()) {
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
        if (target() == null) return;
        for (Direction side : SIDES) {
            BlockPos pos = worldPosition.relative(side);
            target.redstone.hear(side.getOpposite(), level.getSignal(pos, side));
            target.comparator.hear(side.getOpposite(), comparatorSignalFrom(level, pos));
        }
    }

    private static int comparatorSignalFrom(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.hasAnalogOutputSignal() && !leadsElsewhere(state) ? state.getAnalogOutputSignal(level, pos) : 0;
    }

    int signalAt(Direction side) {
        return redstone.shown[side.ordinal()];
    }

    /** A comparator of today does not say where it is, so it sees the strongest of all. */
    int comparatorSignal() {
        return IntStream.of(comparator.shown).max().orElse(0);
    }

    // What is behind the other end

    private static boolean leadsElsewhere(BlockState state) {
        return state.getBlock() instanceof MiniPortalBlock || state.getBlock() instanceof RelayBlock;
    }

    /** The state behind the other end, or null if nothing can be reached. */
    @Nullable BlockState stateBehind(Direction side) {
        MiniPortalBlockEntity end = target();
        if (end == null) return null;
        BlockPos pos = end.worldPosition.relative(side.getOpposite());
        return end.level.isLoaded(pos) ? end.level.getBlockState(pos) : null;
    }

    private <T> @Nullable T behind(BlockCapability<T, @Nullable Direction> capability, Direction side) {
        BlockState state = stateBehind(side);
        if (state == null || leadsElsewhere(state)) return null;
        return target.level.getCapability(capability, target.worldPosition.relative(side.getOpposite()), side);
    }

    @Nullable IItemHandler itemsBehind(Direction side) {
        return behind(Capabilities.ItemHandler.BLOCK, side);
    }

    @Nullable IFluidHandler fluidsBehind(Direction side) {
        return behind(Capabilities.FluidHandler.BLOCK, side);
    }

    /** Hands on energy. In a loop of wires it would come back here for ever, so whatever comes back is refused. */
    <T> T withEnergyBehind(Direction side, T otherwise, Function<EnergyReceiver, T> action) {
        int bit = 1 << side.ordinal();
        EnergyReceiver receiver = (busySides & bit) != 0 ? null : behind(GTCapabilities.ENERGY_RECEIVER, side);
        if (receiver == null) return otherwise;
        busySides |= bit;
        try {
            return action.apply(receiver);
        } finally {
            busySides &= ~bit;
        }
    }

    public @Nullable IItemHandler items(@Nullable Direction side) {
        return side != null && isOpen() ? new PortalItems(this, side) : null;
    }

    public @Nullable IFluidHandler fluids(@Nullable Direction side) {
        return side != null && isOpen() ? new PortalFluids(this, side) : null;
    }

    public @Nullable EnergyReceiver energy(@Nullable Direction side) {
        return side != null && isOpen() ? new PortalEnergy(this, side) : null;
    }
}
