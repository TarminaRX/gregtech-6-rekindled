package gregtech.machine.crucible;

import gregtech.machine.multiblock.MultiblockPartBlock;
import gregtech.machine.multiblock.MultiblockPartBlockEntity;
import gregtech.machine.multiblock.PartRole.Port;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.HashSet;
import java.util.Set;

/** A block that molten metal can flow out of: a crucible, or a crossing that leads to one. */
public interface MetalSource {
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
        return pourAt(level, pos.relative(side), side.getOpposite(), taker, visited);
    }

    private static boolean pourAt(Level level, BlockPos pos, Direction side, MetalTaker taker, Set<BlockPos> visited) {
        if (level.getBlockState(pos).getBlock() instanceof MetalSource source) return source.pour(level, pos, side, taker, visited);
        // The walls of a large crucible lead to its main block.
        return level.getBlockEntity(pos) instanceof MultiblockPartBlockEntity part && part.role().allows(Port.CRUCIBLE)
                && part.main() != null && pourAt(level, part.target(), side, taker, visited);
    }

    /** Whether a mold stops looking for anything else here. As in the original, any part of a large machine makes it do so. */
    static boolean isSource(Level level, BlockPos pos) {
        Block block = level.getBlockState(pos).getBlock();
        return block instanceof MetalSource || block instanceof MultiblockPartBlock;
    }
}
