package gregtech.worldgen.ground;

import gregtech.registry.GTOreBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/**
 * A round patch of a new ground, three chunks across, that replaces the upper layers of the old one. Pits, turf and black sand are such
 * patches, which differ in what they replace.
 *
 * @param state       the new ground
 * @param top         where the search starts, relative to the level of the sea
 * @param bottom      the lowest block, relative to the level of the sea
 * @param depth       how many layers it has at most
 * @param replaced    what it replaces anywhere
 * @param alsoBelow   what it replaces as well, once it has begun
 * @param staysUnder  whether a block has to stay, given what is above it, so that nothing loses its footing
 */
record Patch(BlockState state, int top, int bottom, int depth, Predicate<BlockState> replaced, Predicate<BlockState> alsoBelow,
             BiPredicate<BlockState, BlockState> staysUnder) {
    static final int SIZE = 48;
    /** Where each row of the shape begins. It is symmetric in all directions. */
    private static final int[] ROWS = {16, 12, 8, 6, 4, 4, 3, 3, 2, 2, 2, 2, 1, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0};
    private static final int FALL_DELAY = 2;

    static boolean isInShape(int row, int column) {
        int begin = ROWS[Math.min(row, SIZE - 1 - row)];
        return column >= begin && column < SIZE - begin;
    }

    void generate(WorldGenLevel level, int minX, int minZ, int waterLevel) {
        for (int row = 0; row < SIZE; row++) {
            for (int column = 0; column < SIZE; column++) {
                if (isInShape(row, column)) generateColumn(level, minX - 16 + row, minZ - 16 + column, waterLevel);
            }
        }
    }

    private void generateColumn(WorldGenLevel level, int x, int z, int waterLevel) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, waterLevel + top + 1, z);
        BlockState above = level.getBlockState(pos);
        int layers = 0;
        for (int y = waterLevel + top; y >= waterLevel + bottom && layers < depth; y--) {
            pos.setY(y);
            BlockState present = level.getBlockState(pos);
            BlockState last = above;
            above = present;
            if (present == state) {
                layers++;
                continue;
            }
            if (!Surroundings.isFull(present)) {
                if (layers > 0) break;
                continue;
            }
            if (replaced.test(present)) {
                if (layers == 0 && staysUnder.test(present, last)) continue;
            } else if (layers == 0) {
                continue;
            } else if (!alsoBelow.test(present)) {
                break;
            }
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
            if (state.getBlock() instanceof FallingBlock && FallingBlock.isFree(level.getBlockState(pos.below()))) {
                level.scheduleTick(pos.immutable(), state.getBlock(), FALL_DELAY);
            }
            layers++;
        }
    }

    /** Sand with ores in it. */
    static boolean isSandOre(BlockState state) {
        return Ores.SAND.contains(state.getBlock());
    }

    static boolean isGravel(BlockState state) {
        return state.is(Blocks.GRAVEL) || Ores.GRAVEL.contains(state.getBlock());
    }

    /** Looked up late, because all blocks have to be there. */
    private static final class Ores {
        static final Set<Block> SAND = in("sand", "red_sand");
        static final Set<Block> GRAVEL = in("gravel");

        private static Set<Block> in(String... hosts) {
            Set<Block> blocks = Collections.newSetFromMap(new IdentityHashMap<>());
            GTOreBlocks.all().forEach((type, ores) -> {
                if (Set.of(hosts).contains(type.host())) ores.values().forEach(ore -> blocks.add(ore.get()));
            });
            return blocks;
        }
    }
}
