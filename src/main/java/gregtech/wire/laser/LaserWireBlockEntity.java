package gregtech.wire.laser;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.pipe.ConnectorBlock;
import gregtech.registry.GTLaserWire;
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
 * One piece of laser wire. Light visits a network in the same order as current does, so it uses the same {@link WireRoute}.
 * There is no loss and no limit, so a route holds for light of any strength.
 */
public final class LaserWireBlockEntity extends BlockEntity implements WireNode {
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final int FIRST_CLEAN_UP = 16;

    private final WireLoad load = new WireLoad(Long.MAX_VALUE, Long.MAX_VALUE, 0);
    private final EnergyReceiver[] sides = new EnergyReceiver[DIRECTIONS.length];
    /** The way of light that comes in on each side. */
    private final @Nullable WireRoute[] routes = new WireRoute[DIRECTIONS.length];
    private final WireNode.Neighbour[] machines = new WireNode.Neighbour[DIRECTIONS.length];
    private final List<WireRoute> routesPast = new ArrayList<>();
    private int cleanUpAt = FIRST_CLEAN_UP;

    public LaserWireBlockEntity(BlockPos pos, BlockState state) {
        super(GTLaserWire.WIRE_ENTITY.get(), pos, state);
        for (Direction side : DIRECTIONS) {
            sides[side.ordinal()] = (type, strength, packets, simulate) -> insert(side, type, strength, packets, simulate);
        }
    }

    public @Nullable EnergyReceiver energyReceiver(@Nullable Direction side) {
        return side == null ? null : sides[side.ordinal()];
    }

    private long insert(Direction side, EnergyType type, long strength, long packets, boolean simulate) {
        if (type != EnergyType.LIGHT || strength == 0 || packets <= 0 || !isConnected(side) || isRemoved()) return 0;
        if (simulate) return packets;
        WireRoute route = routes[side.ordinal()];
        if (route == null || !route.isValid()) {
            route = new WireRoute(this, side.ordinal(), Math.abs(strength));
            routes[side.ordinal()] = route;
        }
        return route.send(strength, packets, level.getGameTime());
    }

    private boolean isConnected(Direction side) {
        return ConnectorBlock.isConnected(getBlockState(), side);
    }

    /** What went through in the last tick, in LU. */
    public long powerLastTick() {
        return load.powerLastTick(level.getGameTime());
    }

    // Being on the way of light

    @Override
    public WireLoad load() {
        return load;
    }

    @Override
    public boolean isReady() {
        return !isRemoved();
    }

    /** It never burns, whatever goes through. */
    @Override
    public void burn() {}

    @Override
    public @Nullable Neighbour neighbour(int number) {
        Direction side = DIRECTIONS[number];
        if (!isConnected(side)) return null;
        BlockPos pos = worldPosition.relative(side);
        // Wires in chunks that are not loaded join in later.
        if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof LaserWireBlockEntity wire) {
            return new Neighbour.Wire(wire, wire.isConnected(side.getOpposite()) ? side.getOpposite().ordinal() : -1);
        }
        if (machines[number] == null) machines[number] = new Neighbour.Machine(pos, consumerAt(pos, side.getOpposite()));
        return machines[number];
    }

    /** It works for whatever will be there, also if that is nothing at the moment. */
    private Consumer consumerAt(BlockPos pos, Direction side) {
        BlockCapabilityCache<EnergyReceiver, @Nullable Direction> cache = BlockCapabilityCache.create(
                GTCapabilities.ENERGY_RECEIVER, (ServerLevel) level, pos, side, () -> !isRemoved(), () -> {});
        return (strength, packets) -> {
            EnergyReceiver receiver = cache.getCapability();
            return receiver == null ? 0 : receiver.insert(EnergyType.LIGHT, strength, packets, false);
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
    public void onLoad() {
        super.onLoad();
        if (level.isClientSide) return;
        for (Direction side : DIRECTIONS) {
            BlockPos pos = worldPosition.relative(side);
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof LaserWireBlockEntity wire) wire.forgetRoutes();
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
        forgetRoutes();
    }

    private void forgetRoutes() {
        routesPast.forEach(WireRoute::invalidate);
        routesPast.clear();
    }
}
