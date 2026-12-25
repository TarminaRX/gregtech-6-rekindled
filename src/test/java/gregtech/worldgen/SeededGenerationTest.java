package gregtech.worldgen;

import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.ServerWorldExtension;
import gregtech.TerrainLevel;
import gregtech.block.OreBlockTypes;
import gregtech.block.OreKind;
import gregtech.block.litter.RockBlockEntity;
import gregtech.block.plant.GlowtusBlock;
import gregtech.material.Material;
import gregtech.material.ReferenceDataLoader;
import gregtech.material.ResourceNames;
import gregtech.registry.GTOreBlocks;
import gregtech.registry.GTPlacedRocks;
import gregtech.registry.MaterialItemLookup;
import gregtech.worldgen.bedrock.BedrockOreGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Ores in bedrock with what leads to them, and what lies on the ground, in chunks that the game itself generates. */
@ExtendWith({EphemeralTestServerProvider.class, ServerWorldExtension.class})
class SeededGenerationTest {
    private static final int BOTTOM = -64;

    /** The original has 47 of them, one of which needs another mod. The rest belong to dimensions of other mods. */
    @Test
    void everyBedrockOreOccursAsOftenAsInTheOriginal(MinecraftServer server) {
        Map<String, Integer> expected = new TreeMap<>();
        Map<OreDimension, Set<String>> seen = new HashMap<>();
        for (JsonObject generator : generators(BedrockOreGenerator.ORIGINAL_CLASS)) {
            assertEquals(!generator.get("name").getAsString().equals("ore.bedrock.hexorium"), generator.get("enabled").getAsBoolean());
            if (!generator.get("enabled").getAsBoolean()) continue;
            expected.put(generator.get("name").getAsString() + "/" + generator.get("material").getAsString(), generator.get("probability").getAsInt());
        }
        assertEquals(46, expected.size());
        int chunks = 700;
        for (OreDimension dimension : OreDimension.values()) {
            Map<String, Integer> counts = new TreeMap<>();
            for (int x = 0; x < chunks; x++) {
                for (int z = 0; z < chunks; z++) {
                    dimension.generator().seeded().bedrockOres(4711, new ChunkPos(x - 350, z - 350)).forEach(ore -> counts.merge(ore.name(), 1, Integer::sum));
                }
            }
            seen.put(dimension, counts.keySet());
            counts.forEach((name, count) -> {
                double mean = (double) chunks * chunks / expected.get(name);
                assertTrue(Math.abs(count - mean) < 5 * Math.sqrt(mean) + 1, dimension + " " + name + ": " + count + " instead of " + mean);
            });
        }
        assertEquals(33, seen.get(OreDimension.OVERWORLD).size(), seen.toString());
        assertEquals(40, seen.get(OreDimension.NETHER).size(), seen.toString());
        assertEquals(Set.of(), seen.get(OreDimension.END));
    }

    @Test
    void aRealChunkLeadsDownToItsBedrockOre(MinecraftServer server) {
        ServerLevel level = TerrainLevel.create(server, "bedrock");
        try {
            int checked = 0;
            for (ChunkPos chunk : chunksWithOre(level, OreDimension.OVERWORLD, pos -> isGrassland(level, pos))) {
                BedrockOreGenerator ore = OreDimension.OVERWORLD.generator().seeded().bedrockOres(level.getSeed(), chunk).getFirst();
                checkMound(level, chunk, ore.material(), "slate", BOTTOM);
                checkTrails(level, chunk, ore.material(), BOTTOM + 7, 62);

                int rocks = 0;
                int flowers = 0;
                for (BlockPos pos : BlockPos.betweenClosed(chunk.getBlockAt(-8, 60, -8), chunk.getBlockAt(23, 200, 23))) {
                    BlockState state = level.getBlockState(pos);
                    if (isRockOf(level, pos, "oreRaw", ore.material())) rocks++;
                    if (state.is(ore.flower().getBlock())) {
                        flowers++;
                        assertTrue(state.canSurvive(level, pos));
                    }
                }
                assertTrue(rocks + flowers > 5, ore.name() + " at " + chunk + " has " + rocks + " rocks and " + flowers + " flowers");
                checked++;
            }
            assertEquals(2, checked);
        } finally {
            TerrainLevel.close(level);
        }
    }

    @Test
    void theNetherHasThemInItsFloor(MinecraftServer server) {
        ServerLevel level = server.getLevel(Level.NETHER);
        for (ChunkPos chunk : chunksWithOre(level, OreDimension.NETHER, pos -> true)) {
            BedrockOreGenerator ore = OreDimension.NETHER.generator().seeded().bedrockOres(level.getSeed(), chunk).getFirst();
            checkMound(level, chunk, ore.material(), "netherrack", 0);
        }
    }

    /** Most chunks have none, and nothing else is down there. */
    @Test
    void otherChunksKeepTheirBedrock(MinecraftServer server) {
        ServerLevel level = TerrainLevel.create(server, "plain_bedrock");
        try {
            for (int x = 0; x < 4; x++) {
                for (int z = 0; z < 4; z++) {
                    ChunkPos chunk = new ChunkPos(x * 3, z * 3);
                    if (OreDimension.OVERWORLD.hasOreInBedrock(level.getSeed(), chunk)) continue;
                    level.getChunk(chunk.x, chunk.z);
                    for (BlockPos pos : BlockPos.betweenClosed(chunk.getBlockAt(0, BOTTOM, 0), chunk.getBlockAt(15, 0, 15))) {
                        String name = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString();
                        assertFalse(name.startsWith(GregTech.MOD_ID), name + " at " + pos);
                        if (pos.getY() == BOTTOM) assertEquals("minecraft:bedrock", name);
                    }
                }
            }
        } finally {
            TerrainLevel.close(level);
        }
    }

    @Test
    void rocksAndSticksLieOnTheGround(MinecraftServer server) {
        ServerLevel level = TerrainLevel.create(server, "litter");
        try {
            ChunkPos forest = find(level, chunk -> isAll(level, chunk, Biomes.FOREST), 3);
            int sticks = 0;
            int plain = 0;
            int hints = 0;
            int wrong = 0;
            for (ChunkPos chunk : ChunkPos.rangeClosed(forest, 2).toList()) {
                level.getChunk(chunk.x, chunk.z);
                for (BlockPos pos : BlockPos.betweenClosed(chunk.getBlockAt(0, -64, 0), chunk.getBlockAt(15, 200, 15))) {
                    BlockState state = level.getBlockState(pos);
                    if (state.is(GTPlacedRocks.STICK.get())) sticks++;
                    if (!state.is(GTPlacedRocks.ROCK.get())) continue;
                    assertTrue(pos.getY() > 1);
                    RockBlockEntity rock = (RockBlockEntity) level.getBlockEntity(pos);
                    if (rock.rock().isEmpty()) plain++;
                    else if (isHint(level, pos, rock)) hints++;
                    else wrong++;
                }
            }
            // 25 chunks with 12 columns each, a third or half of which get one, and one in 128 surfaces.
            assertTrue(sticks > 80 && sticks < 200, sticks + " sticks");
            assertTrue(plain > 0 && plain < 30, plain + " plain rocks");
            assertTrue(hints > 50, hints + " hints");
            // Flint and meteorites, and what stands above a cave that opened up later.
            assertTrue(wrong < 25, wrong + " of " + hints + " rocks say something else than the ground");
        } finally {
            TerrainLevel.close(level);
        }
    }

    @Test
    void glowtusFloatsInJunglesOnly(MinecraftServer server) {
        ServerLevel level = TerrainLevel.create(server, "glowtus");
        try {
            TagKey<Biome> jungle = BiomeTags.IS_JUNGLE;
            Set<Block> found = new HashSet<>();
            for (ChunkPos chunk : ChunkPos.rangeClosed(find(level, chunk -> isAll(level, chunk, jungle), 1), 5).toList()) {
                level.getChunk(chunk.x, chunk.z);
                for (BlockPos pos : BlockPos.betweenClosed(chunk.getBlockAt(0, 60, 0), chunk.getBlockAt(15, 140, 15))) {
                    BlockState state = level.getBlockState(pos);
                    if (!(state.getBlock() instanceof GlowtusBlock)) continue;
                    assertTrue(state.canSurvive(level, pos));
                    found.add(state.getBlock());
                }
            }
            assertTrue(found.size() > 3, found.toString());
        } finally {
            TerrainLevel.close(level);
        }
    }

    /** Fewer than 36 blocks are ore: a sixth of them normal, a third small, and one for sure. */
    private static void checkMound(ServerLevel level, ChunkPos chunk, Material ore, String ground, int bottom) {
        level.getChunk(chunk.x, chunk.z);
        int normal = count(level, chunk, 5, 10, bottom, bottom, block("bedrock", OreKind.NORMAL, ore));
        int small = count(level, chunk, 5, 10, bottom, bottom, block("bedrock", OreKind.SMALL, ore));
        assertTrue(normal >= 1 && normal < 18 && small > 2 && small < 24, normal + " and " + small + " in bedrock");
        assertEquals(256 - normal - small, count(level, chunk, 0, 15, bottom, bottom, Blocks.BEDROCK));
        int above = count(level, chunk, 1, 14, bottom + 3, bottom + 3, block(ground, OreKind.NORMAL, ore));
        int smallAbove = count(level, chunk, 1, 14, bottom + 3, bottom + 3, block(ground, OreKind.SMALL, ore));
        assertTrue(above > 12 && smallAbove > 35, above + " and " + smallAbove + " in " + ground);
    }

    private static void checkTrails(ServerLevel level, ChunkPos chunk, Material ore, int from, int to) {
        int sections = 0;
        for (int y = from; y < to; y += 8) {
            int found = 0;
            for (BlockPos pos : BlockPos.betweenClosed(chunk.getBlockAt(0, y, 0), chunk.getBlockAt(15, Math.min(to, y + 8) - 1, 15))) {
                String name = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).getPath();
                if (name.startsWith("small_ore/") && name.endsWith("/" + ResourceNames.toSnakeCase(ore.name()))) found++;
            }
            if (found > 0) sections++;
        }
        assertTrue(sections >= 9, "Trails in " + sections + " of 14 parts of the way");
    }

    private static int count(ServerLevel level, ChunkPos chunk, int from, int to, int fromY, int toY, Block block) {
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(chunk.getBlockAt(from, fromY, from), chunk.getBlockAt(to, toY, to))) {
            if (level.getBlockState(pos).is(block)) count++;
        }
        return count;
    }

    private static Block block(String host, OreKind kind, Material material) {
        return GTOreBlocks.all().get(OreBlockTypes.get(host, kind)).get(material).get();
    }

    private static boolean isRockOf(ServerLevel level, BlockPos pos, String form, Material material) {
        return level.getBlockEntity(pos) instanceof RockBlockEntity rock && MaterialItemLookup.contentOf(rock.rock())
                .filter(content -> content.form().name().equals(form) && content.material().equals(material)).isPresent();
    }

    /** Whether the column below really has what the rock says. */
    private static boolean isHint(ServerLevel level, BlockPos pos, RockBlockEntity rock) {
        var content = MaterialItemLookup.contentOf(rock.rock());
        if (content.isEmpty()) return false;
        String name = ResourceNames.toSnakeCase(content.get().material().name());
        for (BlockPos below = pos.below(); below.getY() > 0; below = below.below()) {
            String path = BuiltInRegistries.BLOCK.getKey(level.getBlockState(below).getBlock()).getPath();
            if (path.endsWith("/" + name) || path.equals(name) || path.contains("/" + name + "/")) return true;
        }
        return false;
    }

    private static List<ChunkPos> chunksWithOre(ServerLevel level, OreDimension dimension, Predicate<ChunkPos> condition) {
        List<ChunkPos> found = new ArrayList<>();
        for (int x = 0; x < 600 && found.size() < 2; x++) {
            for (int z = 0; z < 600 && found.size() < 2; z++) {
                ChunkPos chunk = new ChunkPos(x, z);
                if (dimension.generator().seeded().bedrockOres(level.getSeed(), chunk).size() == 1 && condition.test(chunk)) found.add(chunk);
            }
        }
        return found;
    }

    private static boolean isGrassland(ServerLevel level, ChunkPos chunk) {
        return ChunkPos.rangeClosed(chunk, 1).allMatch(near -> isAll(level, near, Biomes.PLAINS) || isAll(level, near, Biomes.FOREST));
    }

    private static boolean isAll(ServerLevel level, ChunkPos chunk, ResourceKey<Biome> biome) {
        return level.getUncachedNoiseBiome(QuartPos.fromSection(chunk.x), QuartPos.fromBlock(80), QuartPos.fromSection(chunk.z)).is(biome);
    }

    private static boolean isAll(ServerLevel level, ChunkPos chunk, TagKey<Biome> biomes) {
        return level.getUncachedNoiseBiome(QuartPos.fromSection(chunk.x), QuartPos.fromBlock(80), QuartPos.fromSection(chunk.z)).is(biomes);
    }

    private static ChunkPos find(ServerLevel level, Predicate<ChunkPos> condition, int around) {
        for (int distance = 0; distance < 600; distance += 4) {
            for (int along = -distance; along <= distance; along += 4) {
                for (ChunkPos middle : List.of(new ChunkPos(along, distance), new ChunkPos(distance, along))) {
                    if (ChunkPos.rangeClosed(middle, around).allMatch(condition)) return middle;
                }
            }
        }
        throw new AssertionError("There is no such place");
    }

    private static List<JsonObject> generators(String className) {
        List<JsonObject> found = new ArrayList<>();
        ReferenceDataLoader.readEach("worldgen.json", "generators", JsonObject.class, generator -> {
            if (generator.get("class").getAsString().equals(className)) found.add(generator);
        });
        return found;
    }
}
