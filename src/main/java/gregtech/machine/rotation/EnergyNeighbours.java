package gregtech.machine.rotation;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/** The blocks around a machine that it can give energy to. It remembers them, because it asks for them every tick. */
public final class EnergyNeighbours {
    private final BlockEntity owner;
    private final Map<Direction, BlockCapabilityCache<EnergyReceiver, @Nullable Direction>> caches = new EnumMap<>(Direction.class);

    public EnergyNeighbours(BlockEntity owner) {
        this.owner = owner;
    }

    /** What is on a side, or null if nothing there takes energy. Only on the server. */
    public @Nullable EnergyReceiver get(Direction side) {
        BlockCapabilityCache<EnergyReceiver, @Nullable Direction> cache = caches.get(side);
        if (cache == null) {
            cache = BlockCapabilityCache.create(GTCapabilities.ENERGY_RECEIVER, (ServerLevel) owner.getLevel(),
                    owner.getBlockPos().relative(side), side.getOpposite(), () -> !owner.isRemoved(), () -> {});
            caches.put(side, cache);
        }
        return cache.getCapability();
    }

    /** @return how many packets were used */
    public long insert(Direction side, EnergyType type, long size, long packets) {
        EnergyReceiver receiver = get(side);
        return receiver == null ? 0 : receiver.insert(type, size, packets, false);
    }

    /** They stop getting news about the blocks around once their owner is gone. */
    public void forget() {
        caches.clear();
    }
}
