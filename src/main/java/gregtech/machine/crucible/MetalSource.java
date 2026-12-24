package gregtech.machine.crucible;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

import java.util.HashSet;
import java.util.Set;

/** A block that molten metal can flow out of: a crucible, or a crossing that leads to one. */
interface MetalSource {
    /**
     * Offers what it has until something is taken.
     *
     * @param side    the side of this block that the metal leaves through
     * @param visited crossings on the way here, so that a circle of them ends somewhere
     * @return whether anything was taken
     */
    boolean pour(Level level, BlockPos pos, Direction side, MetalTaker taker, Set<BlockPos> visited);

    /** Lets metal flow from the block next to a position, if that is a source. */
    static boolean pourFrom(Level level, BlockPos pos, Direction side, MetalTaker taker) {
        return pourFrom(level, pos, side, taker, new HashSet<>());
    }

    static boolean pourFrom(Level level, BlockPos pos, Direction side, MetalTaker taker, Set<BlockPos> visited) {
        BlockPos sourcePos = pos.relative(side);
        return level.getBlockState(sourcePos).getBlock() instanceof MetalSource source
                && source.pour(level, sourcePos, side.getOpposite(), taker, visited);
    }

    static boolean isSource(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof MetalSource;
    }
}
