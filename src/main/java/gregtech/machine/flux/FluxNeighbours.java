package gregtech.machine.flux;

import gregtech.energy.EnergyType;
import gregtech.machine.rotation.EnergyNeighbours;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/** Gives energy to machines of this mod in its own packets, and to those of other mods as flux. */
public final class FluxNeighbours {
    private final BlockEntity owner;
    private final EnergyNeighbours own;
    private final Map<Direction, BlockCapabilityCache<IEnergyStorage, @Nullable Direction>> foreign = new EnumMap<>(Direction.class);

    /** @param own what the owner uses for everything else */
    public FluxNeighbours(BlockEntity owner, EnergyNeighbours own) {
        this.owner = owner;
        this.own = own;
    }

    /** @return how many packets were used */
    public long insert(Direction side, EnergyType type, long size, long packets) {
        // Machines of this mod know their own kinds of energy and never take one for another.
        if (FluxExchange.fluxPerPacket(type, size) == 0 || own.get(side) != null) return own.insert(side, type, size, packets);
        return give(storage(side), type, size, packets);
    }

    /**
     * Gives packets to a machine of another mod.
     *
     * @param storage may be null
     * @return how many packets were used
     */
    public static long give(@Nullable IEnergyStorage storage, EnergyType type, long size, long packets) {
        long flux = FluxExchange.fluxPerPacket(type, size);
        if (storage == null || flux == 0 || packets <= 0) return 0;
        return FluxExchange.packetsUsed(storage.receiveEnergy(FluxExchange.offer(flux, packets), false), flux, packets);
    }

    private @Nullable IEnergyStorage storage(Direction side) {
        return foreign.computeIfAbsent(side, key -> BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, (ServerLevel) owner.getLevel(),
                owner.getBlockPos().relative(side), side.getOpposite(), () -> !owner.isRemoved(), () -> {})).getCapability();
    }

    /** Has to be called once the owner is gone. */
    public void forget() {
        foreign.clear();
    }
}
