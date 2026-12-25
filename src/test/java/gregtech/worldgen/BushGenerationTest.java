package gregtech.worldgen;

import gregtech.ServerWorldExtension;
import gregtech.TerrainLevel;
import gregtech.block.plant.Berry;
import gregtech.block.plant.BerryBushBlock;
import gregtech.block.plant.BerryBushBlockEntity;
import gregtech.block.plant.BushPart;
import gregtech.registry.GTBushes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Berry bushes in chunks that the game itself generates. */
@ExtendWith({EphemeralTestServerProvider.class, ServerWorldExtension.class})
@Timeout(120)
class BushGenerationTest {
    @Test
    void bushesStandInWoods(MinecraftServer server) {
        ServerLevel level = TerrainLevel.create(server, "bushes");
        try {
            int middles = 0;
            int twigs = 0;
            int onSoil = 0;
            Set<Item> known = new HashSet<>();
            Berry.wild().forEach(berry -> known.add(berry.item()));
            for (ChunkPos chunk : ChunkPos.rangeClosed(findForest(level), 2).toList()) {
                level.getChunk(chunk.x, chunk.z);
                for (BlockPos pos : BlockPos.betweenClosed(chunk.getBlockAt(0, 50, 0), chunk.getBlockAt(15, 200, 15))) {
                    BlockState state = level.getBlockState(pos);
                    if (!state.is(GTBushes.BUSH.get())) continue;
                    BerryBushBlockEntity bush = assertInstanceOf(BerryBushBlockEntity.class, level.getBlockEntity(pos));
                    assertTrue(known.contains(bush.berry()), bush.berry() + " at " + pos);
                    assertEquals(3, state.getValue(BerryBushBlock.STAGE));
                    BushPart part = state.getValue(BerryBushBlock.PART);
                    if (part == BushPart.MIDDLE) {
                        middles++;
                        if (level.getBlockState(pos.below()).is(Blocks.DIRT)) onSoil++;
                    } else {
                        twigs++;
                        BlockPos middle = pos.relative(part.side());
                        if (level.hasChunkAt(middle)) assertEquals(BushPart.MIDDLE, level.getBlockState(middle).getValue(BerryBushBlock.PART), pos.toString());
                    }
                }
            }
            // 25 chunks, one in four with a bush of three middles on average, unless water or a trunk is in the way.
            assertTrue(middles > 3 && middles < 50, middles + " middles");
            assertTrue(twigs > middles && twigs < 6 * middles, twigs + " twigs around " + middles + " middles");
            assertEquals(middles, onSoil);
        } finally {
            TerrainLevel.close(level);
        }
    }

    private static ChunkPos findForest(ServerLevel level) {
        for (int distance = 0; distance < 600; distance += 4) {
            for (int along = -distance; along <= distance; along += 4) {
                ChunkPos middle = new ChunkPos(along, distance);
                if (ChunkPos.rangeClosed(middle, 2).allMatch(chunk -> level.getUncachedNoiseBiome(QuartPos.fromSection(chunk.x), QuartPos.fromBlock(80),
                        QuartPos.fromSection(chunk.z)).is(Biomes.FOREST))) return middle;
            }
        }
        throw new AssertionError("There is no such place");
    }
}
