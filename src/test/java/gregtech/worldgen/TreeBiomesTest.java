package gregtech.worldgen;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.TerrainLevel;
import gregtech.block.tree.DeadWood;
import gregtech.block.tree.TreeBeamBlock;
import gregtech.block.tree.TreeType;
import gregtech.block.tree.TreeTypes;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTTrees;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Trees and dead logs grow where the original's own code lets them, as the exporter has asked it. */
@ExtendWith(EphemeralTestServerProvider.class)
class TreeBiomesTest {
    /** A name that the original only knows from another mod, so it was not asked. It counts as plains there. */
    private static final String MEADOW = "meadow";

    private static JsonObject reference(String name) {
        return ReferenceRecipes.readMatching("tree-biomes.json", entry -> entry.get("name").getAsString().equals(name)).getFirst();
    }

    private static Set<String> names(JsonArray biomes) {
        Set<String> names = new TreeSet<>();
        biomes.forEach(biome -> names.add(biome.getAsString().toLowerCase(Locale.ROOT)));
        if (names.contains("plains")) names.add(MEADOW);
        return names;
    }

    /** The biomes of today that count as one of the old ones for ores. */
    private static Set<String> today(MinecraftServer server, Set<String> oldNames) {
        return server.registryAccess().lookupOrThrow(Registries.BIOME).listElements().filter(biome -> biome.is(BiomeTags.IS_OVERWORLD))
                .filter(biome -> OldBiomes.namesOf(biome.key()).stream().anyMatch(oldNames::contains))
                .map(Holder::getRegisteredName).collect(Collectors.toCollection(TreeSet::new));
    }

    private static Set<String> withFeature(MinecraftServer server, String feature) {
        int step = GenerationStep.Decoration.TOP_LAYER_MODIFICATION.ordinal();
        return server.registryAccess().lookupOrThrow(Registries.BIOME).listElements().filter(biome -> {
            var steps = biome.value().getGenerationSettings().features();
            return steps.size() > step && steps.get(step).stream().anyMatch(placed -> placed.getRegisteredName().equals("gregtech:" + feature));
        }).map(Holder::getRegisteredName).collect(Collectors.toCollection(TreeSet::new));
    }

    private static Set<String> names(HolderSet<Biome> biomes) {
        return biomes.stream().map(Holder::getRegisteredName).collect(Collectors.toCollection(TreeSet::new));
    }

    @Test
    void treesLikeTheSameBiomesAsInTheOriginal(MinecraftServer server) {
        for (TreeType tree : TreeTypes.ALL) {
            JsonObject original = reference("tree." + tree.name().replace("_", ""));
            TreesOnSurfaceFeature.Configuration config = (TreesOnSurfaceFeature.Configuration) server.registryAccess()
                    .registryOrThrow(Registries.CONFIGURED_FEATURE)
                    .getOrThrow(ResourceKey.create(Registries.CONFIGURED_FEATURE, GregTech.id("trees_on_surface/" + tree.name()))).config();
            assertEquals(1, original.get("amount").getAsInt());
            assertEquals(original.get("probability").getAsInt(), config.rarity(), tree.name());
            assertEquals(today(server, names(original.getAsJsonArray("biomes"))), names(config.biomes()), tree.name());
            assertEquals(today(server, names(original.getAsJsonArray("spoiledBy"))), names(config.avoided()), tree.name());
            // Rainbowood is the only one that can be anywhere.
            boolean isAnywhere = tree == TreeTypes.RAINBOWOOD;
            assertEquals(isAnywhere ? 8192 : 0, config.rarityElsewhere());
            Set<String> withTrees = withFeature(server, "trees_on_surface/" + tree.name());
            if (!isAnywhere) assertEquals(names(config.biomes()), withTrees, tree.name());
            else assertEquals(names(server.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(BiomeTags.IS_OVERWORLD)), withTrees);
        }
    }

    @Test
    void deadLogsLieInTheSameBiomesAsInTheOriginal(MinecraftServer server) {
        Map<DeadWood, String> names = Map.of(DeadWood.DEAD, "log.dry", DeadWood.ROTTEN, "log.rotten", DeadWood.MOSSY, "log.mossy", DeadWood.FROZEN, "log.frozen");
        names.forEach((wood, name) -> {
            JsonObject original = reference(name);
            assertEquals(original.get("probability").getAsInt(), wood.rarity());
            Set<String> expected = today(server, names(original.getAsJsonArray("biomes")));
            assertEquals(expected, new TreeSet<>(wood.biomes()), name);
            assertEquals(expected, withFeature(server, "dead_logs/" + wood.getSerializedName()), name);
        });
    }

    /** The game itself generates pieces of the world, with all that vanilla puts into them. */
    @Test
    void realSwampsHaveWillowsAndRottenLogs(MinecraftServer server) {
        Map<String, Integer> found = generate(server, "swamp", Biomes.SWAMP, 2);
        assertTrue(found.getOrDefault("log/willow", 0) >= 5 && found.getOrDefault("leaves/willow", 0) > 100, found.toString());
        assertTrue(found.getOrDefault("log/rotten", 0) >= 6, found.toString());
        assertEquals(Set.of(), without(found, "willow", "/rotten", "/mossy", "/rainbowood"));
    }

    @Test
    void realJunglesHaveBlueMahoeAndCinnamon(MinecraftServer server) {
        Map<String, Integer> found = generate(server, "jungle", Biomes.JUNGLE, 2);
        assertTrue(found.getOrDefault("log/blue_mahoe", 0) + found.getOrDefault("log/cinnamon", 0) >= 4, found.toString());
        assertEquals(Set.of(), without(found, "/blue_mahoe", "/cinnamon", "/rotten", "/rainbowood"));
    }

    @Test
    void realForestsHaveMaples(MinecraftServer server) {
        Map<String, Integer> found = generate(server, "forest", Biomes.FOREST, 3);
        assertTrue(found.getOrDefault("log/maple", 0) >= 9 && found.getOrDefault("leaves/maple", 0) > 200, found.toString());
        assertEquals(Set.of(), without(found, "/maple", "/dead", "/mossy", "/rainbowood"));
    }

    private static Set<String> without(Map<String, Integer> found, String... expected) {
        return found.keySet().stream().filter(block -> Stream.of(expected).noneMatch(block::contains)).collect(Collectors.toSet());
    }

    /** All of our blocks of wood in all chunks up to so far around the middle of one biome, by name. */
    private static Map<String, Integer> generate(MinecraftServer server, String name, ResourceKey<Biome> biome, int radius) {
        return server.submit(() -> {
            ServerLevel level = TerrainLevel.create(server, "trees_" + name);
            try {
                ChunkPos middle = middleOf(level, biome, radius);
                Predicate<BlockState> isOurs = state -> state.getBlock() instanceof TreeBeamBlock
                        || GTTrees.all().stream().anyMatch(tree -> tree.isTrunk(state) || state.is(tree.leaves().get()));
                Map<String, Integer> found = new HashMap<>();
                for (int x = -radius; x <= radius; x++) {
                    for (int z = -radius; z <= radius; z++) {
                        ChunkAccess chunk = level.getChunk(middle.x + x, middle.z + z);
                        for (BlockPos pos : BlockPos.betweenClosed(chunk.getPos().getBlockAt(0, 50, 0), chunk.getPos().getBlockAt(15, 160, 15))) {
                            BlockState state = chunk.getBlockState(pos);
                            if (!state.isAir() && isOurs.test(state)) found.merge(state.getBlock().builtInRegistryHolder().key().location().getPath(), 1, Integer::sum);
                        }
                    }
                }
                return found;
            } finally {
                TerrainLevel.close(level);
            }
        }).join();
    }

    /** A place with nothing but one biome for a few chunks around. */
    private static ChunkPos middleOf(ServerLevel level, ResourceKey<Biome> biome, int radius) {
        for (int distance = 0; distance < 400; distance += 4) {
            for (int along = -distance; along <= distance; along += 4) {
                for (ChunkPos middle : new ChunkPos[] {new ChunkPos(along, distance), new ChunkPos(distance, along), new ChunkPos(along, -distance), new ChunkPos(-distance, along)}) {
                    if (ChunkPos.rangeClosed(middle, radius + 1).allMatch(chunk -> level.getUncachedNoiseBiome(
                            QuartPos.fromSection(chunk.x), QuartPos.fromBlock(66), QuartPos.fromSection(chunk.z)).is(biome))) return middle;
                }
            }
        }
        throw new AssertionError("No " + biome.location() + " far and wide");
    }
}
