package gregtech.worldgen.surface;

import gregtech.ServerWorldExtension;
import gregtech.TerrainLevel;
import gregtech.TestLevels;
import gregtech.bee.BeeFamily;
import gregtech.bee.BeeStacks;
import gregtech.bee.BeeStage;
import gregtech.bee.Genes;
import gregtech.bee.HiveBlockEntity;
import gregtech.bee.HiveClimate;
import gregtech.registry.GTBees;
import gregtech.worldgen.SeededGenerator.Site;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Hives in chunks that the game generates, and in the ground of other dimensions. */
@ExtendWith({EphemeralTestServerProvider.class, ServerWorldExtension.class})
@Timeout(60)
class HiveGenerationTest {
    private static List<HiveBlockEntity> hivesIn(ServerLevel level, ChunkPos chunk) {
        List<HiveBlockEntity> hives = new ArrayList<>();
        for (BlockEntity entity : level.getChunk(chunk.x, chunk.z).getBlockEntities().values()) if (entity instanceof HiveBlockEntity hive) hives.add(hive);
        return hives;
    }

    /** Combs, a princess and drones of one family. */
    private static BeeFamily check(HiveBlockEntity hive) {
        assertEquals(3, hive.contents().size());
        ItemStack combs = hive.contents().get(0);
        ItemStack princess = hive.contents().get(1);
        ItemStack drones = hive.contents().get(2);
        assertTrue(BeeStacks.is(princess, BeeStage.PRINCESS) && princess.getCount() == 1);
        assertTrue(BeeStacks.is(drones, BeeStage.DRONE));
        Genes genes = princess.get(GTBees.GENES);
        assertEquals(genes, drones.get(GTBees.GENES));
        assertEquals(genes.offspring(), drones.getCount());
        assertEquals((genes.workForce() + 999) / 1000, combs.getCount());
        BeeFamily family = BeeStacks.itemOf(princess).kind().family();
        assertEquals(0, BeeStacks.itemOf(princess).kind().level());
        assertTrue(combs.is(GTBees.comb(family.comb())));
        return family;
    }

    @Test
    void theOverworldHasSomeUndergroundAndUnderOverhangs(MinecraftServer server) {
        ServerLevel level = TerrainLevel.create(server, "hives");
        try {
            Set<BeeFamily> families = EnumSet.noneOf(BeeFamily.class);
            int hives = 0;
            // 121 chunks. Only the inner ones are finished, but each of those is.
            for (ChunkPos chunk : ChunkPos.rangeClosed(new ChunkPos(20, 20), 5).toList()) {
                for (HiveBlockEntity hive : hivesIn(level, chunk)) {
                    BlockPos pos = hive.getBlockPos();
                    families.add(check(hive));
                    hives++;
                    HiveClimate climate = HiveClimate.at(level, pos);
                    Genes genes = hive.contents().get(1).get(GTBees.GENES);
                    assertTrue(genes.endures(climate.temperature(), climate.humidity(), genes.outsideActive()), "They like it at home: " + pos);
                    assertTrue(pos.getY() > 2, pos.toString());
                }
            }
            assertTrue(hives > 5 && hives < 200, hives + " hives of " + families);
            assertTrue(families.size() > 1, families.toString());
        } finally {
            TerrainLevel.close(level);
        }
    }

    /** Fills a chunk so that every block has exactly one open side. */
    private static void fill(ServerLevel level, ChunkPos chunk, Block block) {
        for (BlockPos pos : BlockPos.betweenClosed(chunk.getBlockAt(-1, 15, -1), chunk.getBlockAt(16, 60, 16))) {
            boolean isOpen = Math.floorMod(pos.getX() + 2 * pos.getY() + 3 * pos.getZ(), 7) == 0;
            level.setBlock(pos, isOpen ? Blocks.AIR.defaultBlockState() : block.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static void clear(ServerLevel level, ChunkPos chunk) {
        for (BlockPos pos : BlockPos.betweenClosed(chunk.getBlockAt(-1, 15, -1), chunk.getBlockAt(16, 60, 16))) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static int generate(ServerLevel level, ChunkPos chunk, int dimension, Block ground, BeeFamily family, int color) {
        int hives = 0;
        fill(level, chunk, ground);
        for (int seed = 0; seed < 200; seed++) {
            new HiveGenerator("test").generate(new Site(level, chunk, dimension, new Random(seed), Set.of()));
            for (HiveBlockEntity hive : hivesIn(level, chunk)) {
                assertEquals(family, check(hive));
                assertEquals(color, hive.color());
                hives++;
                level.setBlock(hive.getBlockPos(), ground.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        clear(level, chunk);
        return hives;
    }

    @Test
    void netherAndEndHaveThemInTheirWalls(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        ChunkPos chunk = new ChunkPos(12, 12);
        for (ChunkPos near : ChunkPos.rangeClosed(chunk, 1).toList()) level.getChunk(near.x, near.z);
        // Of 96 heights 45 are filled, and six of seven blocks are solid.
        int nether = generate(level, chunk, -1, Blocks.NETHERRACK, BeeFamily.NETHER, 0xAA0000);
        assertTrue(nether > 50 && nether < 110, nether + " in the Nether");
        // One of three chunks, but there everything from bottom to top is looked at.
        int end = generate(level, chunk, 1, Blocks.END_STONE, BeeFamily.END, 0x00AAAA);
        assertTrue(end > 45 && end < 90, end + " in the End");
        // One in the rock below, and mostly another one under the highest block.
        int overworld = generate(level, chunk, 0, Blocks.STONE, BeeFamily.ROCK, 0xC0C0C0);
        assertTrue(overworld > 300 && overworld <= 400, overworld + " in the overworld");
    }
}
