package gregtech.machine.multiblock.power;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/** The blocks around a large machine that it gives something to every tick. Places that are not loaded have nothing. */
final class Reach<T> {
    private record Place(BlockPos pos, Direction side) {}

    private final BlockEntity owner;
    private final BlockCapability<T, @Nullable Direction> capability;
    private final Map<Place, BlockCapabilityCache<T, @Nullable Direction>> caches = new HashMap<>();

    Reach(BlockEntity owner, BlockCapability<T, @Nullable Direction> capability) {
        this.owner = owner;
        this.capability = capability;
    }

    /** @param side the side of that block through which it goes in */
    @Nullable T at(BlockPos pos, Direction side) {
        return caches.computeIfAbsent(new Place(pos.immutable(), side), place -> BlockCapabilityCache.create(capability,
                (ServerLevel) owner.getLevel(), place.pos, place.side, () -> !owner.isRemoved(), () -> {})).getCapability();
    }

    /** Has to be called when the owner is turned or gone. */
    void forget() {
        caches.clear();
    }
}
