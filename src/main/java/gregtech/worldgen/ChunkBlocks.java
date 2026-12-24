package gregtech.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.Set;
import java.util.function.Predicate;

/**
 * Direct access to the blocks of the one chunk that is being generated.
 *
 * <p>Only for swapping solid blocks: it skips light, height maps and block entities, because those stay the same. That
 * makes replacing the whole ground affordable. x and z may be anywhere in the world but always mean this chunk, so
 * nothing outside of it can be touched.
 */
final class ChunkBlocks implements AutoCloseable {
    private final ChunkAccess chunk;
    private final SurfaceBiomes biomes;
    private final LevelChunkSection[] sections;

    /** Finds the names that the biome at the surface had in the original. */
    interface SurfaceBiomes {
        Set<String> oldNamesAt(int x, int z);
    }

    ChunkBlocks(ChunkAccess chunk, SurfaceBiomes biomes) {
        this.chunk = chunk;
        this.biomes = biomes;
        sections = chunk.getSections();
        for (LevelChunkSection section : sections) section.acquire();
    }

    int minX() {
        return chunk.getPos().getMinBlockX();
    }

    int minZ() {
        return chunk.getPos().getMinBlockZ();
    }

    Set<String> oldBiomeNames(int x, int z) {
        return biomes.oldNamesAt(x, z);
    }

    /** The lowest block of the highest 16 blocks that are not just air. */
    int highestSectionY() {
        int highest = Math.max(0, chunk.getHighestFilledSectionIndex());
        return SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(highest));
    }

    BlockState get(int x, int y, int z) {
        if (chunk.isOutsideBuildHeight(y)) return Blocks.VOID_AIR.defaultBlockState();
        return sections[chunk.getSectionIndex(y)].getBlockState(x & 15, y & 15, z & 15);
    }

    void set(int x, int y, int z, BlockState state) {
        sections[chunk.getSectionIndex(y)].setBlockState(x & 15, y & 15, z & 15, state, false);
    }

    /** Replaces blocks below a height. Costs next to nothing where there are none. */
    void replaceBelow(int maxY, Predicate<BlockState> unwanted, Block replacement) {
        for (int y = chunk.getMinBuildHeight(); y < maxY; y += LevelChunkSection.SECTION_HEIGHT) {
            LevelChunkSection section = sections[chunk.getSectionIndex(y)];
            if (section.hasOnlyAir() || !section.maybeHas(unwanted)) continue;
            for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 15, 15, 15)) {
                if (y + pos.getY() < maxY && unwanted.test(section.getBlockState(pos.getX(), pos.getY(), pos.getZ()))) {
                    section.setBlockState(pos.getX(), pos.getY(), pos.getZ(), replacement.defaultBlockState(), false);
                }
            }
        }
    }

    @Override
    public void close() {
        for (LevelChunkSection section : sections) section.release();
        chunk.setUnsaved(true);
    }
}
