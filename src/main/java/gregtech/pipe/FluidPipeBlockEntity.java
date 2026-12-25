package gregtech.pipe;

import gregtech.cover.CoverAccess;
import gregtech.cover.CoverAccess.GuardedTank;
import gregtech.machine.Climate;
import gregtech.machine.FireSpreader;
import gregtech.machine.HeatDamage;
import gregtech.pipe.flow.PipeFlow;
import gregtech.pipe.flow.PipeTank;
import gregtech.registry.GTPipes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

/**
 * The inside of a fluid pipe.
 *
 * <p>Clients never hear about the contents, so a pipe at work causes no network traffic. There can be many hundreds of
 * them, which is why {@link #tick} looks up nothing that it can remember and creates no objects as long as fluid only
 * moves between pipes.
 */
public final class FluidPipeBlockEntity extends BlockEntity {
    private static final long ROOM_TEMPERATURE = 293;
    /** On average, a pipe that cannot stand its contents lasts this many ticks. */
    static final int TICKS_UNTIL_IT_BREAKS = 100;
    private static final float WORST_BURN = 5;
    private static final int NOT_KNOWN = -1;

    private final FluidPipeType type;
    private final PipeTank<FluidKind>[] tanks;
    /** For each tank, the sides that something came in from since the last tick, as bits. Nothing flows back there. */
    private final byte[] cameFrom;
    private final FluidPipeAccess[] accesses = new FluidPipeAccess[ConnectorBlock.SIDES.length];
    private final FluidPipeAccess accessWithoutSide = new FluidPipeAccess(this, null);
    private final Neighbour[] neighbours = new Neighbour[ConnectorBlock.SIDES.length];
    /** The sides that are open, as bits. It repeats what the block state says, but is faster to read. */
    private int connections;
    private long temperature = ROOM_TEMPERATURE;
    private long temperatureOutside = NOT_KNOWN;
    private long movedLastTick;

    public FluidPipeBlockEntity(BlockPos pos, BlockState state) {
        super(GTPipes.FLUID_PIPE_ENTITY.get(), pos, state);
        type = ((FluidPipeBlock) state.getBlock()).type();
        tanks = createTanks(type);
        cameFrom = new byte[tanks.length];
        for (Direction side : ConnectorBlock.SIDES) accesses[side.ordinal()] = new FluidPipeAccess(this, side);
        connections = connectionsOf(state);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static PipeTank<FluidKind>[] createTanks(FluidPipeType type) {
        PipeTank<FluidKind>[] tanks = new PipeTank[type.size().tanks()];
        for (int i = 0; i < tanks.length; i++) tanks[i] = new PipeTank<>(type.capacity());
        return tanks;
    }

    public FluidPipeType type() {
        return type;
    }

    /** In Kelvin. */
    public long temperature() {
        return temperature;
    }

    /** How much flowed out of all its tanks in the last tick, including what leaked. */
    public long movedLastTick() {
        return movedLastTick;
    }

    public long amountIn(int tank) {
        return tanks[tank].amount();
    }

    public FluidStack contentOf(int tank) {
        return tanks[tank].isEmpty() ? FluidStack.EMPTY : tanks[tank].content().toStack(tanks[tank].amount());
    }

    public IFluidHandler access(@Nullable Direction side) {
        return side == null ? accessWithoutSide : accesses[side.ordinal()];
    }

    /** Whether a side is open. A cover can still keep fluid back there. */
    boolean letsThrough(Direction side) {
        return (connections & 1 << side.ordinal()) != 0;
    }

    /** Whether a fluid may leave on a side. Whatever comes in goes through the capability, where covers are asked anyway. */
    private boolean letsOut(Direction side, FluidKind kind) {
        return letsThrough(side) && (!CoverAccess.isGuarded(this, side) || !CoverAccess.blocksFluidOut(this, side, kind.toStack(1)));
    }

    int fill(@Nullable Direction side, FluidKind kind, int amount, boolean forReal) {
        int tank = tankFor(kind);
        if (tank < 0) return 0;
        if (!forReal) return (int) tanks[tank].room(kind, amount);
        if (side != null) cameFrom[tank] |= (byte) (1 << side.ordinal());
        int added = (int) tanks[tank].add(kind, amount);
        if (added > 0) markUnsaved();
        return added;
    }

    FluidStack drain(FluidKind kind, int amount, boolean forReal) {
        for (PipeTank<FluidKind> tank : tanks) {
            if (!tank.contains(kind)) continue;
            long removed = forReal ? tank.remove(amount) : Math.min(amount, tank.amount());
            if (forReal) markUnsaved();
            return kind.toStack(removed);
        }
        return FluidStack.EMPTY;
    }

    /** The tank that has this fluid already, otherwise the first empty one, or -1 if there is none. */
    private int tankFor(FluidKind kind) {
        int empty = -1;
        for (int i = 0; i < tanks.length; i++) {
            if (tanks[i].contains(kind)) return i;
            if (empty < 0 && tanks[i].isEmpty()) empty = i;
        }
        return empty;
    }

    /** Called by {@link FluidPipeTicker} on the server. */
    void tick(ServerLevel level, PipeFlow<FluidKind> flow) {
        movedLastTick = 0;
        boolean isEmpty = true;
        for (int i = 0; i < tanks.length; i++) {
            PipeTank<FluidKind> tank = tanks[i];
            FluidKind kind = tank.content();
            if (kind != null) {
                temperature = isEmpty ? kind.temperature() : Math.max(temperature, kind.temperature());
                isEmpty = false;
                movedLastTick += PipeLeaks.leak(level, worldPosition, type, tank, kind, temperature);
                for (int chances = PipeLeaks.chancesToBreak(type, kind); chances > 0; chances--) {
                    if (breaks(level)) {
                        vanish(level, false);
                        return;
                    }
                }
            }
            if (temperature > type.maxTemperature()) {
                FireSpreader.lightAllSides(level, worldPosition);
                if (breaks(level)) {
                    vanish(level, true);
                    return;
                }
            }
            if (!tank.isEmpty() && connections != 0) movedLastTick += distribute(level, flow, i);
            cameFrom[i] = 0;
        }
        if (isEmpty) adaptToSurroundings(level);
        if (movedLastTick > 0) markUnsaved();
    }

    private static boolean breaks(ServerLevel level) {
        return level.random.nextInt(TICKS_UNTIL_IT_BREAKS) == 0;
    }

    /** The pipe is gone for good, with everything in it. */
    private void vanish(ServerLevel level, boolean inFlames) {
        for (PipeTank<FluidKind> tank : tanks) tank.set(null, 0);
        if (inFlames) level.setBlockAndUpdate(worldPosition, BaseFireBlock.getState(level, worldPosition));
        else level.removeBlock(worldPosition, false);
    }

    /** An empty pipe gets one Kelvin closer to the temperature outside in every tick. */
    private void adaptToSurroundings(ServerLevel level) {
        if (temperatureOutside == NOT_KNOWN) temperatureOutside = Climate.temperature(level, worldPosition);
        temperature += Long.signum(temperatureOutside - temperature);
    }

    /** Lets the content of a tank flow into everything around and returns how much of it did. */
    private long distribute(ServerLevel level, PipeFlow<FluidKind> flow, int index) {
        PipeTank<FluidKind> tank = tanks[index];
        FluidKind kind = tank.content();
        long moved = kind.isWater() ? fillCauldrons(level, tank) : 0;
        if (tank.isEmpty()) return moved;
        flow.start(tank);
        for (Direction side : ConnectorBlock.SIDES) {
            if ((cameFrom[index] & 1 << side.ordinal()) != 0 || !letsOut(side, kind)) continue;
            Neighbour neighbour = neighbour(level, side);
            IFluidHandler there = neighbour.tanks();
            // Pipes share what they have, also through a cover, instead of filling each other up.
            if (there instanceof GuardedTank guarded && guarded.tank() instanceof FluidPipeAccess) {
                if (guarded.blocksIn(kind.toStack(1))) continue;
                there = guarded.tank();
            }
            if (there instanceof FluidPipeAccess(FluidPipeBlockEntity pipe, Direction itsSide)) {
                pipe.offerTo(flow, kind, tank.amount(), itsSide, this);
            } else if (there != null && !Cauldrons.isAccess(there) && neighbour.takes(kind, tank.amount())) {
                flow.addOutlet(neighbour);
            }
        }
        return moved + flow.finish(tank);
    }

    /** They go before everything else. */
    private long fillCauldrons(ServerLevel level, PipeTank<FluidKind> tank) {
        long moved = 0;
        for (Direction side : ConnectorBlock.SIDES) {
            if (letsOut(side, tank.content()) && Cauldrons.isAccess(neighbour(level, side).tanks())) {
                moved += Cauldrons.fill(level, worldPosition.relative(side), tank);
            }
        }
        return moved;
    }

    /** Takes part in the flow out of another pipe if there is less in this one. */
    private void offerTo(PipeFlow<FluidKind> flow, FluidKind kind, long amountThere, Direction side, FluidPipeBlockEntity from) {
        if (!letsThrough(side)) return;
        int tank = tankFor(kind);
        if (tank < 0 || tanks[tank].amount() >= amountThere) return;
        cameFrom[tank] |= (byte) (1 << side.ordinal());
        flow.addPipe(tanks[tank]);
        // Within a chunk, the pipe that something comes from does this for both.
        if (!isInSameChunk(from.worldPosition)) markUnsaved();
    }

    private boolean isInSameChunk(BlockPos other) {
        return SectionPos.blockToSectionCoord(worldPosition.getX()) == SectionPos.blockToSectionCoord(other.getX())
                && SectionPos.blockToSectionCoord(worldPosition.getZ()) == SectionPos.blockToSectionCoord(other.getZ());
    }

    /** Before a pipe is gone, its content flows into whatever is connected, as far as it fits. */
    void pourIntoNeighbours() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        for (Direction side : ConnectorBlock.SIDES) {
            if (!letsThrough(side)) continue;
            Neighbour neighbour = neighbour(serverLevel, side);
            if (neighbour.tanks() == null || Cauldrons.isAccess(neighbour.tanks())) continue;
            for (PipeTank<FluidKind> tank : tanks) {
                if (!tank.isEmpty() && letsOut(side, tank.content())) tank.remove(neighbour.offer(tank.content(), tank.amount(), true));
            }
        }
        for (PipeTank<FluidKind> tank : tanks) tank.set(null, 0);
    }

    void touch(Entity entity) {
        HeatDamage.touch(entity, temperature, WORST_BURN);
    }

    /** Unlike {@link #setChanged}, this does not bother comparators next to it, which cannot read pipes anyway. */
    private void markUnsaved() {
        if (level != null) level.blockEntityChanged(worldPosition);
    }

    private Neighbour neighbour(ServerLevel level, Direction side) {
        Neighbour neighbour = neighbours[side.ordinal()];
        if (neighbour == null) neighbours[side.ordinal()] = neighbour = new Neighbour(level, side);
        return neighbour;
    }

    /** What is on the other side of a connection. */
    private final class Neighbour implements PipeFlow.Outlet<FluidKind> {
        private final BlockCapabilityCache<IFluidHandler, @Nullable Direction> tanks;

        private Neighbour(ServerLevel level, Direction side) {
            tanks = BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, level, worldPosition.relative(side),
                    side.getOpposite(), () -> !isRemoved(), () -> {});
        }

        private @Nullable IFluidHandler tanks() {
            return tanks.getCapability();
        }

        /** Some tanks only take whole portions, and others only small ones. */
        private boolean takes(FluidKind kind, long amount) {
            return offer(kind, 1, false) > 0 || offer(kind, amount, false) > 0;
        }

        @Override
        public long offer(FluidKind kind, long amount, boolean forReal) {
            IFluidHandler there = tanks();
            return there == null ? 0 : there.fill(kind.toStack(amount), forReal ? FluidAction.EXECUTE : FluidAction.SIMULATE);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel serverLevel) FluidPipeTicker.add(serverLevel, this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        // They stop getting news about their neighbours now.
        Arrays.fill(neighbours, null);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        connections = connectionsOf(state);
    }

    private static int connectionsOf(BlockState state) {
        int connections = 0;
        for (Direction side : ConnectorBlock.SIDES) {
            if (ConnectorBlock.isConnected(state, side)) connections |= 1 << side.ordinal();
        }
        return connections;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag contents = new ListTag();
        for (int i = 0; i < tanks.length; i++) {
            if (tanks[i].isEmpty()) continue;
            CompoundTag content = new CompoundTag();
            content.putByte("tank", (byte) i);
            content.put("fluid", tanks[i].content().toStack(1).save(registries));
            content.putLong("amount", tanks[i].amount());
            content.putByte("came_from", cameFrom[i]);
            contents.add(content);
        }
        if (!contents.isEmpty()) tag.put("contents", contents);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        for (PipeTank<FluidKind> tank : tanks) tank.set(null, 0);
        for (Tag entry : tag.getList("contents", Tag.TAG_COMPOUND)) {
            CompoundTag content = (CompoundTag) entry;
            int tank = content.getByte("tank");
            FluidStack fluid = FluidStack.parseOptional(registries, content.getCompound("fluid"));
            // The fluid is unknown if the mod it came from is gone.
            if (tank < 0 || tank >= tanks.length || fluid.isEmpty()) continue;
            tanks[tank].set(FluidKind.of(fluid), content.getLong("amount"));
            cameFrom[tank] = content.getByte("came_from");
        }
    }
}
