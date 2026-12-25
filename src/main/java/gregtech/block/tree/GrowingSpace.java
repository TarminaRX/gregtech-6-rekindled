package gregtech.block.tree;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The place where a tree grows. All coordinates are relative to its lowest log.
 *
 * <p>Trees of the original replace everything that is not a full opaque block, as {@code BlockBaseSapling.canPlaceTree}
 * and {@code Block.canBeReplacedByLeaves} say: plants, snow and leaves, but water and glass as well.
 */
public record GrowingSpace(WorldGenLevel level, BlockPos origin) {

    /** The tallest trunk that fits. It needs a free block above itself, unless it has the most logs there can be. */
    int height(int most) {
        for (int y = 1; y < most; y++) {
            if (origin.getY() + y >= level.getMaxBuildHeight() || !isFree(0, y, 0)) return y - 1;
        }
        return most;
    }

    boolean isFree(int x, int y, int z) {
        return isReplaceable(level, origin.offset(x, y, z));
    }

    public static boolean isReplaceable(WorldGenLevel level, BlockPos pos) {
        return !level.getBlockState(pos).isSolidRender(level, pos);
    }

    BlockState at(int x, int y, int z) {
        return level.getBlockState(origin.offset(x, y, z));
    }

    void placeIfFree(int x, int y, int z, BlockState state) {
        if (isFree(x, y, z)) place(x, y, z, state);
    }

    void place(int x, int y, int z, BlockState state) {
        level.setBlock(origin.offset(x, y, z), state, Block.UPDATE_ALL);
    }
}
