package gregtech.worldgen.dungeon;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.zip.GZIPInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Whole dungeons of the original, block by block. The exporter let the original build them in a world of a fixed kind of ground,
 * and {@link SampleGround} is the same ground here.
 */
class DungeonSamplesTest {
    /** The original's rooms by its names, and those of the port. */
    private static final Map<String, String> KINDS = Map.ofEntries(Map.entry("DungeonChunkRoomWorkshop", "Workshop"),
            Map.entry("DungeonChunkRoomMiningBedrock", "BedrockMiningRoom"), Map.entry("DungeonChunkRoomLibraryNormal", "NormalLibrary"),
            Map.entry("DungeonChunkRoomFarmMobs", "MobFarm"), Map.entry("DungeonChunkRoomFarmCrop", "CropFarm"),
            Map.entry("DungeonChunkRoomFarmFish", "FishFarm"), Map.entry("DungeonChunkRoomStorage", "StorageRoom"),
            Map.entry("DungeonChunkRoomPortalNether", "NetherPortalRoom"), Map.entry("DungeonChunkRoomPortalEnd", "EndPortalRoom"),
            Map.entry("DungeonChunkRoomEmpty", "EmptyRoom"), Map.entry("DungeonChunkCorridor", "Corridor"),
            Map.entry("DungeonChunkCorridor3", "CrossingCorridor"), Map.entry("DungeonChunkCorridor4", "JunctionCorridor"),
            Map.entry("DungeonChunkEntrance", "Entrance"), Map.entry("DungeonChunkBarracks", "Barracks"));

    record Samples(List<Stone> stones, List<String> keys, List<Integer> moldShapes, List<Integer> dyes, int hexoriumMonoliths,
                   List<String> flowers, List<String> potFlowers, List<Sample> dungeons) {}

    record Stone(String name, List<String> slabs) {}

    record Sample(long seed, int chunkX, int chunkZ, int x, int y, int z, int color, String primary, String secondary, List<String> keys,
                  List<String> layout, List<String> rooms, List<String> palette, List<String> columns, List<String> ores) {}

    static Samples read() throws IOException {
        Path file = Path.of(System.getProperty("gregtech.projectDir"), "reference/dungeon-samples.json.gz");
        try (Reader reader = new InputStreamReader(new GZIPInputStream(Files.newInputStream(file)), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, Samples.class);
        }
    }

    @Test
    void theOriginalsListsAreKnown() throws IOException {
        Samples samples = read();
        assertEquals(samples.stones().stream().map(Stone::name).toList(), Originals.STONES);
        for (Stone stone : samples.stones()) for (int side = 0; side < 6; side++) assertEquals(stone.name() + ".slab." + side, stone.slabs().get(side));
        assertEquals(samples.keys(), Originals.KEYS);
        assertEquals(samples.flowers(), Originals.FLOWERS);
        assertEquals(samples.potFlowers(), Originals.POT_FLOWERS);
        assertEquals(samples.hexoriumMonoliths(), Originals.HEXORIUM_MONOLITHS);
        assertEquals(samples.moldShapes(), java.util.Arrays.stream(Originals.MOLD_SHAPES).boxed().toList());
        assertEquals(samples.dyes(), java.util.Arrays.stream(Originals.DYES).boxed().toList());
    }

    @Test
    void everyMaterialExists() {
        List<String> all = new ArrayList<>();
        for (List<String> list : List.of(Workshop.METALS, StorageRoom.DUSTS, StorageRoom.WOODS, StorageRoom.GEMS, StorageRoom.METALS, StorageRoom.ORES)) all.addAll(list);
        all.addAll(List.of("Redstone", "Sulfur", "Hematite", "Pyrolusite", "Apatite", "Molybdenite", "Bauxite", "Sphalerite", "Tetrahedrite",
                "Cassiterite", "Garnierite", "Galena", "Copper", "Silver", "Gold", "Platinum", "StainlessSteel", "Invar", "SkyStone", "Empty"));
        for (String name : all) gregtech.material.MaterialCatalog.get().material(name);
    }

    @Test
    void layoutsAreTheOriginals() throws IOException {
        for (Sample sample : read().dungeons()) {
            Dungeon dungeon = DungeonBuilder.plan(sample.seed(), sample.chunkX(), sample.chunkZ(), DungeonBuilder.Options.ORIGINAL).dungeon();
            List<String> layout = new ArrayList<>();
            for (byte[] row : dungeon.layout()) {
                StringBuilder text = new StringBuilder();
                for (byte cell : row) text.append(text.isEmpty() ? "" : " ").append(cell);
                layout.add(text.toString());
            }
            assertEquals(sample.layout(), layout, "seed " + sample.seed());
            assertEquals(sample.x(), dungeon.originX(), "seed " + sample.seed());
            assertEquals(sample.z(), dungeon.originZ(), "seed " + sample.seed());
            assertEquals(sample.y(), dungeon.y());
            assertEquals(sample.color(), dungeon.color());
            assertEquals(sample.primary(), dungeon.primary());
            assertEquals(sample.secondary(), dungeon.secondary());
            for (int i = 0; i < 5; i++) {
                String item = sample.keys().get(i).split(" ")[0];
                assertEquals(item, dungeon.keyItems()[i].item() + "/" + dungeon.keyItems()[i].damage());
            }
        }
    }

    @Test
    void everyChunkIsTheOriginalsBlockByBlock() throws IOException {
        List<String> problems = new ArrayList<>();
        Map<String, Integer> compared = new TreeMap<>();
        for (Sample sample : read().dungeons()) {
            SampleGround ground = new SampleGround(true);
            List<DungeonBuilder.Piece> pieces = DungeonBuilder.buildAll(sample.seed(), sample.chunkX(), sample.chunkZ(), ground,
                    DungeonBuilder.Options.ORIGINAL);
            Map<String, String> kinds = new HashMap<>();
            for (DungeonBuilder.Piece piece : pieces) kinds.put(piece.roomX() + "," + piece.roomZ(), piece.kindName());
            for (String room : sample.rooms()) {
                String[] parts = room.split(" ");
                assertEquals(KINDS.get(parts[1]), kinds.get(parts[0]), "seed " + sample.seed() + " room " + parts[0]);
            }

            Map<Long, String> expected = expected(sample);
            Set<Long> ores = new HashSet<>();
            for (String ore : sample.ores()) {
                String[] parts = ore.split(" ");
                ores.add(SampleGround.key(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2])));
            }
            Map<Long, String> actual = new HashMap<>();
            ground.placed().forEach((key, placement) -> actual.put(key, ExportText.of(placement)));
            Set<Long> all = new HashSet<>(expected.keySet());
            all.addAll(actual.keySet());
            for (long key : all) {
                int x = (int) (key >>> 36) - (1 << 20), z = (int) ((key >>> 12) & 0xFFFFFF) - (1 << 20), y = (int) (key & 0xFFF);
                if (y == 254) continue; // The original sets air up there to load chunks.
                String kind = kinds.getOrDefault(((x - sample.x()) >> 4) + "," + ((z - sample.z()) >> 4), "outside");
                // The original's ore in bedrock goes up to y 6, and the port has its own.
                if (!actual.containsKey(key) && ores.contains(key) || y <= 4 && kind.equals("BedrockMiningRoom")) continue;
                String wanted = expected.get(key), found = actual.get(key);
                compared.merge(kind, 1, Integer::sum);
                if (wanted == null || !wanted.equals(found)) {
                    problems.add("seed " + sample.seed() + " " + kind + " at " + x + " " + y + " " + z + ": " + wanted + " but " + found);
                }
            }
        }
        assertTrue(problems.isEmpty(), problems.size() + " differences, for example:\n" + String.join("\n", problems.subList(0, Math.min(40, problems.size())))
                + "\ncompared: " + compared);
    }

    /** Every block that the original placed, by place. */
    static Map<Long, String> expected(Sample sample) {
        Map<Long, String> blocks = new HashMap<>();
        for (String column : sample.columns()) {
            String[] parts = column.split(" ");
            int x = Integer.parseInt(parts[0]), z = Integer.parseInt(parts[1]);
            for (int run = 2; run < parts.length; run++) {
                String[] start = parts[run].split(":");
                int y = Integer.parseInt(start[0]);
                for (String index : start[1].split(",")) {
                    blocks.put(SampleGround.key(x, y, z), ExportText.normalize(sample.palette().get(Integer.parseInt(index))));
                    y++;
                }
            }
        }
        return blocks;
    }
}
