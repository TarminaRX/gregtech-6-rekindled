package gregtech.worldgen.ground;

import gregtech.ServerWorldExtension;
import gregtech.registry.GTPlacedRocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** What needs both the ground and the ores in bedrock. */
@ExtendWith({EphemeralTestServerProvider.class, ServerWorldExtension.class})
class OreAndRockTest {
    @Test
    void coltanHasAVeinInTheBedrock(MinecraftServer server) {
        Terrain.inTerrain(server, "coltan_vein", level -> {
            ChunkPos pos = new ChunkPos(ColtanGenerator.center(level.getSeed()));
            long ores = Terrain.count(level.getChunk(pos.x, pos.z), -64, -64).entrySet().stream()
                    .filter(entry -> BuiltInRegistries.BLOCK.getKey(entry.getKey()).getPath().matches("(small_)?ore/bedrock/coltan")).mapToInt(entry -> entry.getValue()).sum();
            assertTrue(ores > 5 && ores <= 36, ores + " ores in the bedrock");
        });
    }

    @Test
    void rocksLieInTheNether(MinecraftServer server) {
        int rocks = 0;
        for (int x = 20; x < 26; x++) {
            for (int z = 0; z < 6; z++) {
                ChunkAccess chunk = server.getLevel(Level.NETHER).getChunk(x, z);
                for (BlockPos pos : BlockPos.betweenClosed(chunk.getPos().getBlockAt(0, 8, 0), chunk.getPos().getBlockAt(15, 127, 15))) {
                    if (chunk.getBlockState(pos).is(GTPlacedRocks.ROCK.get())) rocks++;
                }
            }
        }
        assertTrue(rocks > 36 && rocks < 36 * 16, rocks + " rocks in 36 chunks");
    }
}
