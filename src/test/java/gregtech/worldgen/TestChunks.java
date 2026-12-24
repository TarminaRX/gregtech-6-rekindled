package gregtech.worldgen;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;

import java.util.Map;
import java.util.TreeMap;

/** Chunks that exist only in memory, so tests need no world. */
final class TestChunks {
    static final int MIN_Y = -64;
    private static final int HEIGHT = 384;

    /** Decides about the block at each place of a chunk. */
    interface Filling {
        BlockState at(int x, int y, int z);
    }

    private TestChunks() {}

    static ProtoChunk empty(MinecraftServer server, int chunkX, int chunkZ) {
        return new ProtoChunk(new ChunkPos(chunkX, chunkZ), UpgradeData.EMPTY, LevelHeightAccessor.create(MIN_Y, HEIGHT),
                server.registryAccess().registryOrThrow(Registries.BIOME), null);
    }

    /** Fills a chunk up to a height, not including it. */
    static ProtoChunk filled(MinecraftServer server, int chunkX, int chunkZ, int fromY, int toY, Filling filling) {
        ProtoChunk chunk = empty(server, chunkX, chunkZ);
        for (int y = fromY; y < toY; y++) {
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    chunk.getSection(chunk.getSectionIndex(y)).setBlockState(x, y & 15, z, filling.at(x, y, z), false);
                }
            }
        }
        return chunk;
    }

    static BlockState get(ProtoChunk chunk, int x, int y, int z) {
        return chunk.getSection(chunk.getSectionIndex(y)).getBlockState(x, y & 15, z);
    }

    /** How many there are of each block between two heights, sorted by name. */
    static Map<String, Integer> count(ProtoChunk chunk, int fromY, int toY) {
        Map<String, Integer> counts = new TreeMap<>();
        for (int y = fromY; y < toY; y++) {
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) counts.merge(nameOf(get(chunk, x, y, z).getBlock()), 1, Integer::sum);
            }
        }
        return counts;
    }

    static String nameOf(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).toString();
    }
}
