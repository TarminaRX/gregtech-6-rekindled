package gregtech.block.tree;

import gregtech.registry.GTTrees.TreeBlocks;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A straight trunk with leaves around its top.
 *
 * @param room      how much height it needs, counted from the lowest log
 * @param lowest    the fewest logs it has
 * @param highest   the most logs
 * @param clearance how far to each side there must be nothing solid
 * @param clearAt   at which height, relative to the first block above the trunk
 */
record CrownedTreeShape(int room, int lowest, int highest, int clearance, int clearAt, Crown crown) implements TreeShape {

    /** Needs no more room than its smallest trunk. */
    CrownedTreeShape(int lowest, int highest, int clearance, int clearAt, Crown crown) {
        this(lowest, lowest, highest, clearance, clearAt, crown);
    }

    @Override
    public boolean grow(GrowingSpace space, TreeBlocks blocks, RandomSource random) {
        int free = space.height(Math.max(room, highest));
        if (free < room) return false;
        int height = chooseHeight(Math.min(free, highest), random);
        for (int x = -clearance; x <= clearance; x++) {
            for (int z = -clearance; z <= clearance; z++) {
                if ((x != 0 || z != 0) && !space.isFree(x, height + clearAt, z)) return false;
            }
        }
        BlockState log = blocks.log().get().defaultBlockState();
        space.place(0, 0, 0, log);
        for (int y = 1; y < height; y++) space.placeIfFree(0, y, 0, log);

        BlockState leaves = blocks.leaves().get().defaultBlockState();
        for (int y = Math.max(1, height + Crown.LOWEST); y <= height + Crown.HIGHEST; y++) {
            for (int x = -Crown.WIDEST; x <= Crown.WIDEST; x++) {
                for (int z = -Crown.WIDEST; z <= Crown.WIDEST; z++) {
                    if ((x != 0 || z != 0 || y >= height) && crown.hasLeaves(x, y - height, z)) space.placeIfFree(x, y, z, leaves);
                }
            }
        }
        return true;
    }

    private int chooseHeight(int most, RandomSource random) {
        // Counted from the top, so that the same random numbers give the same trees as in the original.
        if (room > lowest) return most - random.nextInt(most - lowest + 1);
        return lowest + random.nextInt(most - lowest + 1);
    }
}
