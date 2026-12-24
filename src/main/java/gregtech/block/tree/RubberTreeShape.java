package gregtech.block.tree;

import gregtech.registry.GTTrees;
import gregtech.registry.GTTrees.TreeBlocks;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** A slim cone of 7 to 9 logs, see {@code BlockTreeSaplingAB.grow}. Resin seeps out of the trunk of some of them. */
final class RubberTreeShape implements TreeShape {
    private static final int LOWEST = 7;
    private static final int HIGHEST = 9;
    private static final int RADIUS = 2;
    /** A hole is at least this far below the top, which leaves the lower part of the trunk. */
    private static final int HOLE_BELOW_TOP = 5;

    @Override
    public boolean grow(GrowingSpace space, TreeBlocks blocks, RandomSource random) {
        int room = space.height(HIGHEST);
        if (room < LOWEST) return false;
        int height = LOWEST + random.nextInt(room - LOWEST + 1);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if ((x != 0 || z != 0) && !space.isFree(x, height - 5, z)) return false;
            }
        }
        growTrunk(space, blocks.log().get().defaultBlockState(), height, random);
        growLeaves(space, blocks.leaves().get().defaultBlockState(), height);
        return true;
    }

    private static void growTrunk(GrowingSpace space, BlockState log, int height, RandomSource random) {
        space.place(0, 0, 0, log);
        boolean mayHaveHole = true;
        for (int y = 1; y < height; y++) {
            // Whoever cannot find any hole for a long way around gets one for sure.
            if (mayHaveHole && height - y > HOLE_BELOW_TOP && (random.nextInt(2) == 0
                    || !ResinHoleBlockEntity.isAnyNear(space.level().getLevel(), space.origin()))) {
                mayHaveHole = false;
                Direction side = Direction.from2DDataValue(random.nextInt(4));
                space.place(0, y, 0, GTTrees.RUBBER_RESIN_HOLE.get().defaultBlockState().setValue(ResinHoleBlock.FACING, side));
            } else {
                space.placeIfFree(0, y, 0, log);
            }
        }
    }

    private static void growLeaves(GrowingSpace space, BlockState leaves, int height) {
        space.placeIfFree(0, height, 0, leaves);
        space.placeIfFree(0, height + 1, 0, leaves);
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                if (x == 0 && z == 0) continue;
                for (int below = 1; below <= 5; below++) {
                    if (hasLeaves(x, z, below)) space.placeIfFree(x, height - below, z, leaves);
                }
            }
        }
    }

    /** Whether there are leaves next to the trunk, so many blocks below its top. The cone gets wider downwards. */
    static boolean hasLeaves(int x, int z, int below) {
        if (x == 0 && z == 0 || Math.abs(x) > RADIUS || Math.abs(z) > RADIUS) return false;
        int corner = Math.abs(x * z);
        return switch (below) {
            case 1 -> Math.abs(x) <= 1 && Math.abs(z) <= 1;
            case 2 -> corner < 2;
            case 3, 4 -> corner < 4;
            case 5 -> true;
            default -> false;
        };
    }
}
