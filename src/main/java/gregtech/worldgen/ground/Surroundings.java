package gregtech.worldgen.ground;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** What the original asks about blocks, for those of today. */
public final class Surroundings {
    private Surroundings() {}

    /** {@code isOpaqueCube}. */
    public static boolean isFull(BlockState state) {
        return state.isSolidRender(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    /** {@code Material.rock}. */
    public static boolean isRock(BlockState state) {
        return state.is(BlockTags.MINEABLE_WITH_PICKAXE) && !state.is(BlockTags.ICE);
    }

    /** All of these were dirt with another damage value, or would have been. */
    public static boolean isDirt(BlockState state) {
        return state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL) || state.is(Blocks.ROOTED_DIRT);
    }

    /** {@code Material.wood} and {@code Material.gourd}: what stands on the ground and should not fall. */
    static boolean isPlantStem(BlockState state) {
        return state.is(BlockTags.LOGS) || state.is(BlockTags.PLANKS) || state.is(Blocks.PUMPKIN) || state.is(Blocks.MELON)
                || state.is(Blocks.MUSHROOM_STEM) || state.is(Blocks.MANGROVE_ROOTS);
    }
}
