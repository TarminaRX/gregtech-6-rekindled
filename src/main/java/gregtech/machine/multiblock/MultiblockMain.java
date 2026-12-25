package gregtech.machine.multiblock;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.machine.multiblock.structure.Box;
import gregtech.machine.multiblock.structure.Front;
import gregtech.machine.multiblock.structure.Structures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * The block entity of a main block, which runs a large machine. The original calls it the controller.
 *
 * <p>Parts ask it what they lead to. They only do so while the machine is complete, and check their {@link PartRole}
 * themselves. A side is a direction in the world and belongs to the part, but counts as the same side of the main block.
 */
public interface MultiblockMain {
    Formation formation();

    /** The number of the main block in the original. */
    int number();

    /** Whether it looks as if it was working. Only some structures depend on it, see {@link Structures#of(int, Front, boolean)}. */
    default boolean looksWorking() {
        return false;
    }

    /**
     * What the machine has to look like at the moment. It is asked at every check.
     *
     * @param front DOWN if the machine has none
     */
    default Structure structure(Front front) {
        return Structures.of(number(), front, looksWorking());
    }

    /** Whether a place belongs to the machine, in the coordinates of a {@link Structure}. No other machine can have it then. */
    default boolean owns(Front front, int right, int up, int back) {
        return Box.of(number(), front).contains(right, up, back);
    }

    /**
     * Whether the parts go together, and everything else the machine needs is there. Asked once there is a part in every place.
     *
     * @param counts how many there are of each part, by their numbers
     */
    default boolean isRight(Map<Integer, Integer> counts) {
        return Structures.fits(number(), counts);
    }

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
