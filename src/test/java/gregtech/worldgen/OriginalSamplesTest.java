package gregtech.worldgen;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import gregtech.registry.GTOreBlocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Compares whole chunks, block by block, with what the original's own code makes of the same chunks.
 *
 * <p>The exporter in {@code tools/reference-exporter} ran that code and wrote down the results.
 */
@ExtendWith(EphemeralTestServerProvider.class)
class OriginalSamplesTest {
    /** @param columns the blocks from y = 1 up, for x = 0 with all z first, such as "minecraft:stone:0 7,..." */
    record Sample(String name, long seed, int chunkX, int chunkZ, String biome, int height,
                  List<String> ores, List<String> columns) {}

    /** Marks the places of ores, which are listed separately. */
    private static final String PLACEHOLDER = "minecraft:sponge:0";

    @Test
    void everyBlockIsWhereTheOriginalPutsIt(MinecraftServer server) throws IOException {
        WorldgenData data = WorldgenData.load();
        OreHosts hosts = new OreHosts();
        Map<String, DimensionGenerator> generators = Map.of(
                "overworld", new DimensionGenerator(data, hosts, 0, "GEN_GT", null, Set.of()),
                "overworldWithoutLayers", new DimensionGenerator(data, hosts, 0, "GEN_OVERWORLD", "ORE_OVERWORLD", Set.of()),
                "nether", new DimensionGenerator(data, hosts, -1, "GEN_NETHER", "ORE_NETHER", Set.of()),
                "end", new DimensionGenerator(data, hosts, 1, "GEN_END", "ORE_END", Set.of()));
        List<Sample> samples = readSamples();
        assertEquals(36, samples.size());

        Map<Block, String> oreNames = oreNames();
        List<String> gems = data.randomSmallGems().stream().map(gem -> "small " + gem).toList();
        List<String> differences = new ArrayList<>();
        int ores = 0;
        for (Sample sample : samples) {
            Map<Integer, String> expected = expectedBlocks(sample);
            ProtoChunk chunk = TestChunks.filled(server, sample.chunkX(), sample.chunkZ(), 1, sample.height(),
                    (x, y, z) -> groundOf(sample, x, y, z));
            generators.get(sample.name()).generate(
                    chunk, (x, z) -> Set.of(sample.biome().toLowerCase(Locale.ROOT)), sample.seed());
            for (int y = 1; y < sample.height(); y++) {
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        Block block = TestChunks.get(chunk, x, y, z).getBlock();
                        String actual = oreNames.getOrDefault(block, TestChunks.nameOf(block));
                        String wanted = expected.get(key(x, y, z));
                        if (oreNames.containsKey(block)) ores++;
                        // No seed controls which gem the original takes.
                        boolean sameGem = gems.contains(actual) && gems.contains(wanted);
                        if (!actual.equals(wanted) && !sameGem) {
                            differences.add(sample.name() + " " + sample.seed() + " at " + x + " " + y + " " + z
                                    + ": " + wanted + " became " + actual);
                        }
                    }
                }
            }
        }
        assertEquals(List.of(), differences.stream().limit(20).toList(), differences.size() + " differences");
        assertEquals(samples.stream().mapToInt(sample -> sample.ores().size()).sum(), ores);
    }

    private static List<Sample> readSamples() throws IOException {
        Path file = Path.of(System.getProperty("gregtech.projectDir"), "reference/worldgen-samples.json.gz");
        try (Reader reader = new InputStreamReader(new GZIPInputStream(Files.newInputStream(file)), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, new TypeToken<List<Sample>>() {}.getType());
        }
    }

    private static Map<Integer, String> expectedBlocks(Sample sample) {
        Map<Integer, String> blocks = new HashMap<>();
        for (int column = 0; column < sample.columns().size(); column++) {
            int y = 1;
            for (String run : sample.columns().get(column).split(",")) {
                String[] parts = run.split(" ");
                String name = parts[0].equals(PLACEHOLDER) ? "an ore that is not listed" : modernName(parts[0]);
                for (int i = Integer.parseInt(parts[1]); i > 0; i--) blocks.put(key(column / 16, y++, column % 16), name);
            }
        }
        for (String ore : sample.ores()) {
            String[] parts = ore.split(" ");
            blocks.put(key(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2])),
                    parts[3] + " " + parts[4]);
        }
        return blocks;
    }

    private static String modernName(String nameAndMeta) {
        int separator = nameAndMeta.lastIndexOf(':');
        int meta = Integer.parseInt(nameAndMeta.substring(separator + 1));
        return TestChunks.nameOf(OriginalBlocks.stateOf(nameAndMeta.substring(0, separator), meta).getBlock());
    }

    /** The same ground that {@code SampleChunk} and {@code WorldgenSamples} of the exporter start with. */
    private static BlockState groundOf(Sample sample, int x, int y, int z) {
        List<String> blocks = switch (sample.name()) {
            case "overworld" -> List.of(
                    "stone", "gravel", "sandstone", "cobblestone", "iron_ore", "dirt", "mossy_cobblestone", "sand");
            case "overworldWithoutLayers" -> List.of("stone", "gravel", "dirt");
            case "nether" -> List.of("netherrack", "gravel", "soul_sand");
            case "end" -> List.of("end_stone", "obsidian", "end_stone");
            default -> throw new IllegalArgumentException(sample.name());
        };
        int index = y % 32 == 20 ? 1 + (x + 3 * z) % (blocks.size() - 1) : 0;
        return OriginalBlocks.stateOf("minecraft:" + blocks.get(index), 0);
    }

    /** Names like "small Copper", as in the samples. */
    private static Map<Block, String> oreNames() {
        Map<Block, String> names = new IdentityHashMap<>();
        GTOreBlocks.all().forEach((type, blocks) -> blocks.forEach((material, block) ->
                names.put(block.get(), type.kind().name().toLowerCase(Locale.ROOT) + " " + material.name())));
        return names;
    }

    private static int key(int x, int y, int z) {
        return y << 8 | x << 4 | z;
    }
}
