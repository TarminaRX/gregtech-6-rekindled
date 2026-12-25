package gregtech.machine.multiblock.special;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.stream.Stream;

/** All machines of one kind that are loaded, for those that reach far. Only for the server. */
final class LoadedMachines<T extends BlockEntity> {
    private final Set<T> all = Collections.newSetFromMap(new IdentityHashMap<>());

    /** Can be called in every tick. */
    void add(T machine) {
        all.add(machine);
    }

    /** Clients call this as well, from a thread of their own. */
    void remove(T machine) {
        if (machine.getLevel() != null && !machine.getLevel().isClientSide) all.remove(machine);
    }

    Stream<T> in(Level level) {
        return all.stream().filter(machine -> machine.getLevel() == level);
    }
}
