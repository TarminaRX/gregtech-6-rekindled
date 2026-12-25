package gregtech.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Optional;

/** How the original looks for a place on the ground, see {@code WorldgenOnSurface}. */
final class SurfaceSearch {
    /** Height of the topmost water in the original. */
    static final int WATER_LEVEL = 62;
    /** The search goes from the top to the bottom. */
    private static final int BOTTOM = WATER_LEVEL - 1;
    private static final int TOP = 2 * BOTTOM + 16;

    private SurfaceSearch() {}

    /** The highest full block or fluid, not counting logs and leaves. Empty if it is too high, too low or farmland. */
    static Optional<BlockPos> findGround(WorldGenLevel level, BlockPos column) {
        for (BlockPos pos = column.atY(TOP); pos.getY() >= BOTTOM; pos = pos.below()) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof FarmBlock) return Optional.empty();
            boolean isGround = !state.getFluidState().isEmpty()
                    || state.isSolidRender(level, pos) && !state.is(BlockTags.LOGS) && !state.is(BlockTags.LEAVES);
            if (isGround) return Optional.of(pos);
        }
        return Optional.empty();
    }

    /** Whether any of a chunk's 256 columns is in one of these biomes. */
    static boolean hasBiome(WorldGenLevel level, BlockPos chunk, HolderSet<Biome> biomes) {
        if (biomes.size() == 0) return false;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                BlockPos column = chunk.offset(x, 0, z);
                int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, column.getX(), column.getZ());
                if (biomes.contains(level.getBiome(column.atY(surface)))) return true;
            }
        }
        return false;
    }
}
