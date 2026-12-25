package gregtech.machine.flux;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.EnergyStorage;

/** Stands for the machine of another mod: every sponge has the same store of flux. */
final class ForeignStorage {
    static final Block BLOCK = Blocks.WET_SPONGE;
    private static EnergyStorage storage = new EnergyStorage(0);
    private static boolean isRegistered;

    private ForeignStorage() {}

    /** @return the new content of all sponges */
    static synchronized EnergyStorage empty(int capacity, int perTransfer) {
        if (!isRegistered) register();
        storage = new EnergyStorage(capacity, perTransfer);
        return storage;
    }

    /** The game only does this once at startup. */
    private static void register() {
        try {
            var constructor = RegisterCapabilitiesEvent.class.getDeclaredConstructor();
            constructor.setAccessible(true);
            constructor.newInstance().registerBlock(Capabilities.EnergyStorage.BLOCK, (level, pos, state, entity, side) -> storage, BLOCK);
            isRegistered = true;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}
