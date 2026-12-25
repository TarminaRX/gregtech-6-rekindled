package gregtech.worldgen.ground;

import gregtech.GregTech;
import gregtech.ServerWorldExtension;
import gregtech.fluid.world.SwampBlock;
import gregtech.fluid.world.WaterlikeBlock;
import gregtech.fluid.world.WorldFluidKind;
import gregtech.worldgen.NewChunk;
import gregtech.worldgen.fluid.WaterGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith({EphemeralTestServerProvider.class, ServerWorldExtension.class})
class WaterGenerationTest {
    private static int water(ChunkAccess chunk, Block block) {
        return Terrain.count(chunk, 1, Terrain.SEA_LEVEL).getOrDefault(block, 0);
    }

    /** Vanilla water that is still in the open, which a column from above would reach. */
    private static int leftover(ChunkAccess chunk) {
        int left = 0;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = Terrain.SEA_LEVEL; y > 0; y--) {
                    BlockState state = chunk.getBlockState(chunk.getPos().getBlockAt(x, y, z));
                    if (Surroundings.isFull(state)) break;
                    if (state.is(Blocks.WATER)) left++;
                }
            }
        }
        return left;
    }

    @Test
    void theSeaIsSaltyAndRiversAreNot(MinecraftServer server) {
        Terrain.inTerrain(server, "sea", level -> {
            ChunkPos sea = Terrain.find(level, 2, biome -> biome.is(Biomes.OCEAN) || biome.is(Biomes.DEEP_OCEAN));
            ChunkAccess chunk = level.getChunk(sea.x, sea.z);
            assertTrue(water(chunk, WorldFluidKind.SEA.block()) > 2000, Terrain.count(chunk, 1, Terrain.SEA_LEVEL).toString());
            assertEquals(0, leftover(chunk));
            assertEquals(0, water(chunk, WorldFluidKind.RIVER.block()) + water(chunk, WorldFluidKind.SWAMP.block()));

            ChunkPos river = Terrain.find(level, 0, biome -> biome.is(Biomes.RIVER));
            ChunkAccess inRiver = level.getChunk(river.x, river.z);
            assertTrue(water(inRiver, WorldFluidKind.RIVER.block()) + water(inRiver, WorldFluidKind.SEA.block()) > 50, Terrain.count(inRiver, 1, Terrain.SEA_LEVEL).toString());
            assertEquals(0, leftover(inRiver));
        });
    }

    @Test
    void swampsAreDirtyAndNoWaterReplacesAnythingInland(MinecraftServer server) {
        Terrain.inTerrain(server, "swamp", level -> {
            ChunkPos swamp = Terrain.find(level, 1, biome -> biome.is(Biomes.SWAMP));
            int dirty = 0;
            for (ChunkPos pos : ChunkPos.rangeClosed(swamp, 1).toList()) {
                ChunkAccess chunk = level.getChunk(pos.x, pos.z);
                dirty += water(chunk, WorldFluidKind.SWAMP.block());
                assertEquals(0, leftover(chunk), pos.toString());
                for (BlockPos block : BlockPos.betweenClosed(pos.getBlockAt(0, 40, 0), pos.getBlockAt(15, Terrain.SEA_LEVEL, 15))) {
                    BlockState state = chunk.getBlockState(block);
                    if (state.is(WorldFluidKind.SWAMP.block())) {
                        assertEquals(chunk.getBlockState(block.above()).is(state.getBlock()), state.getValue(SwampBlock.DEEP), block.toString());
                    }
                }
            }
            assertTrue(dirty > 100, dirty + " blocks of dirty water");

            ChunkPos plains = Terrain.find(level, 2, biome -> biome.is(Biomes.PLAINS) || biome.is(Biomes.FOREST));
            ChunkAccess inland = level.getChunk(plains.x, plains.z);
            assertEquals(0, Terrain.count(inland, -63, 100).entrySet().stream().filter(entry -> entry.getKey() instanceof WaterlikeBlock).count());
        });
    }

    /** Dirty water needs ticks, and the rest only where it can move. */
    @Test
    void generatingWaterIsCheap(MinecraftServer server) {
        Terrain.inTerrain(server, "speed", level -> {
            ChunkPos sea = Terrain.find(level, 3, biome -> biome.is(Biomes.OCEAN) || biome.is(Biomes.DEEP_OCEAN));
            int planned = 0;
            for (ChunkPos pos : ChunkPos.rangeClosed(sea, 1).toList()) {
                ChunkAccess chunk = level.getChunk(pos.x, pos.z);
                planned += chunk.getTicksForSerialization().blocks().save(0, block -> BuiltInRegistries.BLOCK.getKey(block).toString()) instanceof ListTag list ? list.size() : 0;
            }
            GregTech.LOGGER.info("SEA {} planned ticks in 9 chunks of sea", planned);
            assertTrue(planned < 9 * 300, planned + " planned ticks");

            ChunkAccess chunk = level.getChunk(sea.x, sea.z);
            GroundGenerator generator = WaterGenerator.sea("ocean.seawater");
            long best = Long.MAX_VALUE;
            for (int i = 0; i < 20; i++) {
                for (BlockPos pos : BlockPos.betweenClosed(chunk.getPos().getBlockAt(0, 1, 0), chunk.getPos().getBlockAt(15, Terrain.SEA_LEVEL, 15))) {
                    if (chunk.getBlockState(pos).is(WorldFluidKind.SEA.block())) chunk.setBlockState(pos, Blocks.WATER.defaultBlockState(), true);
                }
                long start = System.nanoTime();
                generator.generate(new NewChunk(level, chunk, NewChunk.OVERWORLD));
                best = Math.min(best, System.nanoTime() - start);
            }
            GregTech.LOGGER.info("SEA {} ms for a chunk", best / 1e6);
            assertTrue(best < 20_000_000, best / 1e6 + " ms");
            assertTrue(level.getHeight(Heightmap.Types.WORLD_SURFACE, sea.getMiddleBlockX(), sea.getMiddleBlockZ()) >= Terrain.SEA_LEVEL);
        });
    }
}
