package gregtech.wire;

import gregtech.cover.Gauge;
import gregtech.cover.ProgressSource;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.pipe.ConnectorBlock;
import gregtech.registry.GTWires;
import gregtech.wire.flow.WireLoad;
import gregtech.wire.flow.WireNode;
import gregtech.wire.flow.WireRoute;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * One piece of wire in the world.
 *
 * <p>It remembers the {@link WireRoute} of current that comes in here, and which routes of others lead past. As soon as
 * something about it or right next to it changes, all of those are thrown away. Nothing of this is saved. As in the
 * original, a wire that was close to burning is as good as new when it is loaded again.
 */
public final class WireBlockEntity extends BlockEntity implements WireNode, ProgressSource {
    private static final Direction[] DIRECTIONS = Direction.values();
    /** A network of wires with great losses has a different route for every few volts. */
    private static final int MOST_ROUTES_PER_SIDE = 8;
    private static final int FIRST_CLEAN_UP = 16;

    /** One side of a wire, for whoever sends current into it. */
    private final class Side implements EnergyReceiver {
        private final Direction side;
        private final List<WireRoute> routes = new ArrayList<>();

        Side(Direction side) {
            this.side = side;
        }

        @Override
        public long insert(EnergyType type, long voltage, long packets, boolean simulate) {
            if (type != EnergyType.ELECTRICITY || voltage == 0 || packets <= 0 || !isConnected(side)) return 0;
            if (simulate) return packets;
            return ready ? routeFor(Math.abs(voltage)).send(voltage, packets, level.getGameTime()) : 0;
        }

        private WireRoute routeFor(long voltage) {
            // There is hardly ever more than one.
            for (int i = 0; i < routes.size(); i++) if (routes.get(i).holdsFor(voltage)) return routes.get(i);
            routes.removeIf(route -> !route.isValid());
            if (routes.size() == MOST_ROUTES_PER_SIDE) routes.removeFirst().invalidate();
            WireRoute route = new WireRoute(WireBlockEntity.this, side.ordinal(), voltage);
            routes.add(route);
            return route;
        }
    }

    private final WireLoad load;
    private final Side[] sides = new Side[DIRECTIONS.length];
    private final WireNode.Neighbour[] machines = new WireNode.Neighbour[DIRECTIONS.length];
    private final List<WireRoute> routesPast = new ArrayList<>();
    private int cleanUpAt = FIRST_CLEAN_UP;
    private boolean ready;

    public WireBlockEntity(BlockPos pos, BlockState state) {
        super(GTWires.WIRE_ENTITY.get(), pos, state);
        load = ((WireBlock) state.getBlock()).type().createLoad();
        for (Direction side : DIRECTIONS) sides[side.ordinal()] = new Side(side);
    }

    public @Nullable EnergyReceiver energyReceiver(@Nullable Direction side) {
        return side == null ? null : sides[side.ordinal()];
    }

    @Override
    public WireLoad load() {
        return load;
    }

    /** What went through in the last tick, in EU. */
    public long powerLastTick() {
        return load.powerLastTick(level.getGameTime());
    }

    /** In packets, of all that it can carry. */
    @Override
    public Gauge progress() {
        return new Gauge(load.amperesLastTick(level.getGameTime()), ((WireBlock) getBlockState().getBlock()).type().amperage());
    }

    private boolean isConnected(Direction side) {
        return ConnectorBlock.isConnected(getBlockState(), side);
    }

    @Override
    public boolean isReady() {
        return ready;
    }

    @Override
    public @Nullable Neighbour neighbour(int number) {
        Direction side = DIRECTIONS[number];
        if (!isConnected(side)) return null;
        BlockPos pos = worldPosition.relative(side);
        // Wires in chunks that are not loaded join in later.
        if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof WireBlockEntity wire) {
            return new Neighbour.Wire(wire, wire.isConnected(side.getOpposite()) ? side.getOpposite().ordinal() : -1);
        }
        if (machines[number] == null) machines[number] = new Neighbour.Machine(pos, consumerAt(pos, side.getOpposite()));
        return machines[number];
    }

    /** It works for whatever will be there, also if that is nothing at the moment. */
    private Consumer consumerAt(BlockPos pos, Direction side) {
        BlockCapabilityCache<EnergyReceiver, @Nullable Direction> cache = BlockCapabilityCache.create(
                GTCapabilities.ENERGY_RECEIVER, (ServerLevel) level, pos, side, () -> !isRemoved(), () -> {});
        return (voltage, packets) -> {
            EnergyReceiver receiver = cache.getCapability();
            return receiver == null ? 0 : receiver.insert(EnergyType.ELECTRICITY, voltage, packets, false);
        };
    }

    @Override
    public void remember(WireRoute route) {
        if (routesPast.size() >= cleanUpAt) {
            routesPast.removeIf(known -> !known.isValid());
            cleanUpAt = Math.max(FIRST_CLEAN_UP, 2 * routesPast.size());
        }
        routesPast.add(route);
    }

    @Override
    public void burn() {
        // In the next tick, because current is on its way through the network right now.
        level.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
    }

    /** The game calls this at the start of the first tick, which is when a wire of the original begins to conduct. */
    @Override
    public void onLoad() {
        super.onLoad();
        if (level.isClientSide) return;
        load.begin(level.getGameTime());
        ready = true;
        forgetRoutes();
        for (Direction side : DIRECTIONS) {
            BlockPos pos = worldPosition.relative(side);
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof WireBlockEntity wire) wire.forgetRoutes();
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        forgetRoutes();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        ready = false;
        forgetRoutes();
    }

    private void forgetRoutes() {
        routesPast.forEach(WireRoute::invalidate);
        routesPast.clear();
    }
}
