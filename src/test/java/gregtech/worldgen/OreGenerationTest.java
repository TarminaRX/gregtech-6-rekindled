package gregtech.worldgen;

import gregtech.ServerWorldExtension;
import gregtech.TerrainLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lets the game itself generate chunks, with everything that vanilla puts into them. */
@ExtendWith({EphemeralTestServerProvider.class, ServerWorldExtension.class})
class OreGenerationTest {

    @Test
    void theOverworldGetsLayersAboveTheOldBottomOnly(MinecraftServer server) {
        ServerLevel level = TerrainLevel.create(server, "layers");
        try {
            for (int chunk = 0; chunk < 3; chunk++) {
                Map<String, Integer> above = count(level.getChunk(chunk, chunk), 1, 320);
                assertEquals(0, sum(above, "minecraft:(deepslate_.*|copper)_ore|minecraft:raw_.*"), above.toString());
                assertEquals(0, sum(above, "minecraft:(deepslate|granite|diorite|andesite)"), above.toString());
                assertTrue(sum(above, "gregtech:(stone|rock_ore)/.*") > 4000, above.toString());
                assertTrue(sum(above, "gregtech:small_ore/.*") > 30, above.toString());

                Map<String, Integer> below = count(level.getChunk(chunk, chunk), -64, 1);
                assertEquals(0, sum(below, "gregtech:.*"), below.toString());
                assertEquals(0, sum(below, "minecraft:.*_ore|minecraft:raw_.*"), below.toString());
                assertTrue(sum(below, "minecraft:deepslate") > 5000, below.toString());
            }
        } finally {
            TerrainLevel.close(level);
        }
    }

    @Test
    void theNetherGetsItsOwnOres(MinecraftServer server) {
        Map<String, Integer> blocks = new TreeMap<>();
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                count(server.getLevel(Level.NETHER).getChunk(x, z), 0, 128).forEach((name, amount) -> blocks.merge(name, amount, Integer::sum));
            }
        }
        assertEquals(0, sum(blocks, "minecraft:nether_(quartz|gold)_ore"), blocks.toString());
        assertTrue(sum(blocks, "gregtech:small_ore/netherrack/.*") > 100, blocks.toString());
        assertEquals(0, sum(blocks, "gregtech:small_ore/.*/ancient_debris"), blocks.toString());
        assertEquals(0, sum(blocks, "gregtech:ore/.*"), blocks.toString());
    }

    @Test
    void theEndGetsVeins(MinecraftServer server) {
        Map<String, Integer> blocks = new TreeMap<>();
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                count(server.getLevel(Level.END).getChunk(x, z), 0, 128).forEach((name, amount) -> blocks.merge(name, amount, Integer::sum));
            }
        }
        assertTrue(sum(blocks, "gregtech:small_ore/end_stone/.*") > 100, blocks.toString());
        assertTrue(sum(blocks, "gregtech:ore/end_stone/.*") > 100, blocks.toString());
    }

    @Test
    void biomesHaveTheFeatures(MinecraftServer server) {
        checkBiomes(server, BiomeTags.IS_OVERWORLD, "gregtech:ores_overworld");
        checkBiomes(server, BiomeTags.IS_NETHER, "gregtech:ores_nether");
        checkBiomes(server, BiomeTags.IS_END, "gregtech:ores_end");
    }

    @Test
    void threadsDoNotDisturbEachOther(MinecraftServer server) {
        for (OreDimension dimension : OreDimension.values()) {
            List<ProtoChunk> chunks = IntStream.range(0, 32).mapToObj(i -> TestChunks.filled(
                    server, i % 4, 1, 1, 100, (x, y, z) -> groundOf(dimension))).toList();
            chunks.parallelStream().forEach(chunk -> dimension.generator().generate(chunk, (x, z) -> Set.of("forest"), 99));
            for (int i = 4; i < chunks.size(); i++) {
                assertEquals(allBlocks(chunks.get(i % 4)), allBlocks(chunks.get(i)), dimension + " chunk " + i);
            }
        }
    }

    private static void checkBiomes(MinecraftServer server, TagKey<Biome> tag, String ores) {
        HolderSet<Biome> biomes = server.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(tag);
        assertFalse(biomes.stream().toList().isEmpty());
        for (Holder<Biome> biome : biomes) {
            List<HolderSet<PlacedFeature>> steps = biome.value().getGenerationSettings().features();
            List<String> features = steps.stream().flatMap(HolderSet::stream).map(Holder::getRegisteredName).toList();
            assertEquals(1, features.stream().filter(ores::equals).count(), biome.getRegisteredName());
            assertTrue(steps.get(GenerationStep.Decoration.TOP_LAYER_MODIFICATION.ordinal()).stream()
                    .anyMatch(feature -> feature.getRegisteredName().equals(ores)));
            assertEquals(List.of(), features.stream().filter(name -> name.matches(
                    "minecraft:ore_(coal|iron|gold|diamond|redstone|lapis|quartz|emerald|copper|granite|diorite|andesite).*")).toList(), biome.getRegisteredName());
        }
    }

    private static BlockState groundOf(OreDimension dimension) {
        return switch (dimension) {
            case OVERWORLD -> Blocks.STONE.defaultBlockState();
            case NETHER -> Blocks.NETHERRACK.defaultBlockState();
            case END -> Blocks.END_STONE.defaultBlockState();
        };
    }

    private static List<BlockState> allBlocks(ProtoChunk chunk) {
        return BlockPos.betweenClosedStream(0, 1, 0, 15, 99, 15)
                .map(pos -> TestChunks.get(chunk, pos.getX(), pos.getY(), pos.getZ())).toList();
    }

    private static int sum(Map<String, Integer> counts, String pattern) {
        return counts.entrySet().stream().filter(entry -> entry.getKey().matches(pattern)).mapToInt(Map.Entry::getValue).sum();
    }

    private static Map<String, Integer> count(ChunkAccess chunk, int fromY, int toY) {
        Map<String, Integer> counts = new TreeMap<>();
        BlockPos.betweenClosedStream(chunk.getPos().getMinBlockX(), fromY, chunk.getPos().getMinBlockZ(),
                        chunk.getPos().getMaxBlockX(), toY - 1, chunk.getPos().getMaxBlockZ())
                .forEach(pos -> counts.merge(
                        BuiltInRegistries.BLOCK.getKey(chunk.getBlockState(pos).getBlock()).toString(), 1, Integer::sum));
        return counts;
    }
}
