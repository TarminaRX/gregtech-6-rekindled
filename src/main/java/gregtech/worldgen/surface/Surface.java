package gregtech.worldgen.surface;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

/** What the original wants to know about the ground, for blocks of today. */
public final class Surface {
    private static final int OVERWORLD = 0;
    private static final int SEA_LEVEL = 62;
    private static final int LAVA_LEVEL_OF_THE_NETHER = 31;
    private static final int NETHER = -1;

    private Surface() {}

    /** The original's {@code WD.waterLevel}. */
    public static int waterLevel(int dimension) {
        return dimension == NETHER ? LAVA_LEVEL_OF_THE_NETHER : SEA_LEVEL;
    }

    /**
     * The highest place to look for the ground. Mountains of today are higher than what the original looks at, and nothing
     * would lie on top of them.
     */
    static int top(WorldGenLevel level, int dimension, int highest, int x, int z) {
        return dimension != OVERWORLD ? highest : Math.max(highest, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z));
    }

    /**
     * Looks down for the first full block or liquid. Plants, snow, logs and leaves are not in the way.
     *
     * @return null if there is none, or if it is farmland
     */
    public static @Nullable BlockPos findGround(WorldGenLevel level, int dimension, int highest, int lowest, int x, int z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, top(level, dimension, highest, x, z), z);
        for (; pos.getY() >= lowest; pos.move(0, -1, 0)) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) continue;
            if (state.getBlock() instanceof FarmBlock) return null;
            if (!state.getFluidState().isEmpty() || isFull(state) && !state.is(BlockTags.LOGS) && !state.is(BlockTags.LEAVES)) return pos.immutable();
        }
        return null;
    }

    public static boolean isFull(BlockState state) {
        return state.isSolidRender(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    /** {@code Material.grass} and {@code Material.ground}. */
    public static boolean isSoil(BlockState state) {
        return state.is(BlockTags.DIRT);
    }

    /** {@code Material.sand}, which gravel and soul sand were as well. */
    public static boolean isSand(BlockState state) {
        return state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL) || state.is(BlockTags.SOUL_SPEED_BLOCKS);
    }

    public static boolean isRock(BlockState state) {
        return state.is(BlockTags.MINEABLE_WITH_PICKAXE) && !state.is(BlockTags.ICE);
    }

    /** {@code WD.easyRep}: air, plants, snow, fire and leaves. */
    public static boolean isReplaceable(BlockState state) {
        if (!state.getFluidState().isEmpty()) return false;
        Block block = state.getBlock();
        return state.isAir() || block instanceof BushBlock || block instanceof SnowLayerBlock || block instanceof BaseFireBlock
                || state.is(BlockTags.LEAVES) || state.is(BlockTags.REPLACEABLE_BY_TREES);
    }

    /** Takes out what is there, and with it the upper half of a tall plant. */
    public static void clear(WorldGenLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof DoublePlantBlock)) return;
        BlockPos other = state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.LOWER ? pos.above() : pos.below();
        if (level.getBlockState(other).is(state.getBlock())) level.setBlock(other, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
    }
}
