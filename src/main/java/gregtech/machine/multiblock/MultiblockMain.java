package gregtech.machine.multiblock;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * The block entity of a main block, which runs a large machine. The original calls it the controller.
 *
 * <p>Parts ask it what they lead to. They only do so while the machine is complete, and check their {@link PartRole}
 * themselves. A side is a direction in the world and belongs to the part, but counts as the same side of the main block.
 */
public interface MultiblockMain {
    Formation formation();

    /**
     * What the machine has to look like at the moment. It is asked at every check, so it may depend on what the machine is
     * doing, or on what somebody has built.
     */
    Structure structure();

    default @Nullable IItemHandler partItems(BlockPos part, @Nullable Direction side) {
        return null;
    }

    default @Nullable IFluidHandler partFluids(BlockPos part, @Nullable Direction side) {
        return null;
    }

    default @Nullable EnergyReceiver partEnergy(BlockPos part, @Nullable Direction side) {
        return null;
    }

    /** Whether energy comes out of a part there, so that wires and axles connect to it. Sending it is up to the machine. */
    default boolean givesEnergy(EnergyType type, BlockPos part, Direction side) {
        return false;
    }

    /** Somebody walks over one of the parts. */
    default void onStep(BlockPos part, Entity entity) {}
}
