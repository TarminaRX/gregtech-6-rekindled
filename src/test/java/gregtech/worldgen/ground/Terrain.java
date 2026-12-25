package gregtech.worldgen.ground;

import gregtech.TerrainLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.ChunkAccess;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;


/** Finds places in real terrain. */
final class Terrain {
    static final int SEA_LEVEL = 62;

    private Terrain() {}

    static void inTerrain(MinecraftServer server, String name, Consumer<ServerLevel> test) {
        ServerLevel level = TerrainLevel.create(server, name);
        try {
            test.accept(level);
        } finally {
            // New villages tell the server about their beds and bells later. In a closed level that would wait forever.
            while (server.pollTask()) Thread.onSpinWait();
            TerrainLevel.close(level);
        }
    }

    /** The nearest chunk whose surroundings all have such a biome at the surface. */
    static ChunkPos find(ServerLevel level, int radius, Predicate<Holder<Biome>> biome) {
        for (int distance = 0; distance < 400; distance += 2) {
            for (int along = -distance; along <= distance; along += 2) {
                for (ChunkPos middle : List.of(new ChunkPos(along, distance), new ChunkPos(distance, along),
                        new ChunkPos(along, -distance), new ChunkPos(-distance, along))) {
                    if (ChunkPos.rangeClosed(middle, radius).allMatch(chunk -> biome.test(level.getUncachedNoiseBiome(
                            QuartPos.fromSection(chunk.x) + 2, QuartPos.fromBlock(SEA_LEVEL), QuartPos.fromSection(chunk.z) + 2)))) return middle;
                }
            }
        }
        throw new AssertionError("No such biome far and wide");
    }

    static Map<Block, Integer> count(ChunkAccess chunk, int fromY, int toY) {
        Map<Block, Integer> counts = new HashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(chunk.getPos().getBlockAt(0, fromY, 0), chunk.getPos().getBlockAt(15, toY, 15))) {
            counts.merge(chunk.getBlockState(pos).getBlock(), 1, Integer::sum);
        }
        return counts;
    }
}
