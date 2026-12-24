package gregtech.worldgen;

import gregtech.GregTech;
import gregtech.ServerWorldExtension;
import gregtech.TerrainLevel;
import gregtech.TestLevels;
import gregtech.block.tree.TreeType;
import gregtech.block.tree.TreeTypes;
import gregtech.registry.GTTrees;
import gregtech.registry.GTTrees.TreeBlocks;
import gregtech.worldgen.TreesOnSurfaceFeature.Configuration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith({EphemeralTestServerProvider.class, ServerWorldExtension.class})
class TreeGenerationTest {
    private static final Set<String> OLD_RUBBER_BIOMES = Set.of("taiga", "taigahills", "cold taiga", "cold taiga hills", "mega taiga", "mega taiga hills");
    private static final int GROUND = 100;

    /** Every biome that counts as one of these for ores counts for trees as well, and no other. */
    @Test
    void rubberTreesGrowInEveryTaiga(MinecraftServer server) {
        Set<String> expected = server.registryAccess().registryOrThrow(Registries.BIOME).registryKeySet().stream()
                .filter(biome -> biome.location().getNamespace().equals("minecraft"))
                .filter(biome -> OldBiomes.namesOf(biome).stream().anyMatch(OLD_RUBBER_BIOMES::contains))
                .map(biome -> biome.location().toString()).collect(Collectors.toSet());
        Set<String> withTrees = server.registryAccess().lookupOrThrow(Registries.BIOME).listElements()
                .filter(biome -> hasTrees(biome, TreeTypes.RUBBER)).map(Holder::getRegisteredName).collect(Collectors.toSet());
        assertEquals(expected, withTrees);
        assertEquals(Set.copyOf(TreeTypes.RUBBER.generation().biomes()), withTrees);
    }

    private static boolean hasTrees(Holder<Biome> biome, TreeType tree) {
        var steps = biome.value().getGenerationSettings().features();
        int last = GenerationStep.Decoration.TOP_LAYER_MODIFICATION.ordinal();
        return steps.size() > last && steps.get(last).stream().anyMatch(feature -> feature.getRegisteredName().equals("gregtech:trees_on_surface/" + tree.name()));
    }

    @Test
    void oneInFiveChunksGetsATree(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        fill(level, Blocks.GRASS_BLOCK);
        Configuration real = configuration(server, "trees_on_surface/rubber");
        assertEquals(5, real.rarity());
        assertEquals(0, treesIn(level, real, 100), "This is not a taiga");

        Configuration here = here(level, real, 5);
        int trees = treesIn(level, here, 1000);
        assertTrue(trees > 150 && trees < 250, trees + " of 1000");
        clear(level);
    }

    /** Only the highest full block counts, and trees do not grow on top of each other. */
    @Test
    void treesNeedOpenGround(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        Configuration always = here(level, configuration(server, "trees_on_surface/rubber"), 1);
        for (Block ground : new Block[] {Blocks.GRASS_BLOCK, Blocks.PODZOL, Blocks.DIRT, Blocks.COARSE_DIRT}) {
            fill(level, ground);
            assertEquals(20, treesIn(level, always, 20), ground.toString());
        }
        for (Block ground : new Block[] {Blocks.SAND, Blocks.STONE, Blocks.FARMLAND, Blocks.WATER, Blocks.MYCELIUM}) {
            fill(level, ground);
            assertEquals(0, treesIn(level, always, 20), ground.toString());
        }
        // Snow, plants, logs and leaves are not in the way, but water is.
        fill(level, Blocks.GRASS_BLOCK);
        for (Block cover : new Block[] {Blocks.SNOW, Blocks.FERN, Blocks.SPRUCE_LEAVES}) {
            layer(level, GROUND + 1, cover);
            assertEquals(20, treesIn(level, always, 20), cover.toString());
        }
        layer(level, GROUND + 1, Blocks.WATER);
        assertEquals(0, treesIn(level, always, 20));
        clear(level);
    }

    /** The game itself generates a piece of forest, with all that vanilla puts into it. */
    @Test
    void aRealTaigaHasRubberTrees(MinecraftServer server) {
        ServerLevel level = TerrainLevel.create(server, "taiga");
        try {
            ChunkPos taiga = middleOfTaiga(level);
            TreeBlocks tree = GTTrees.get(TreeTypes.RUBBER);
            int logs = 0;
            int leaves = 0;
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    ChunkAccess chunk = level.getChunk(taiga.x + x, taiga.z + z);
                    for (BlockPos pos : BlockPos.betweenClosed(chunk.getPos().getBlockAt(0, 60, 0), chunk.getPos().getBlockAt(15, 160, 15))) {
                        if (tree.isTrunk(chunk.getBlockState(pos))) logs++;
                        if (chunk.getBlockState(pos).is(tree.leaves().get())) leaves++;
                    }
                }
            }
            // Five trees on average.
            assertTrue(logs >= 12 && leaves > 150, logs + " logs and " + leaves + " leaves");
        } finally {
            TerrainLevel.close(level);
        }
    }

    /** A place with nothing but taiga for a few chunks around, so that every one of them can have a tree. */
    private static ChunkPos middleOfTaiga(ServerLevel level) {
        for (int distance = 0; distance < 200; distance += 4) {
            for (int along = -distance; along <= distance; along += 4) {
                for (ChunkPos middle : List.of(new ChunkPos(along, distance), new ChunkPos(distance, along))) {
                    if (ChunkPos.rangeClosed(middle, 3).allMatch(chunk -> level.getUncachedNoiseBiome(
                            QuartPos.fromSection(chunk.x), QuartPos.fromBlock(80), QuartPos.fromSection(chunk.z)).is(Biomes.TAIGA))) return middle;
                }
            }
        }
        throw new AssertionError("No taiga far and wide");
    }

    /** How many of so many tries put up a tree. Each one is removed again. */
    private static int treesIn(ServerLevel level, Configuration configuration, int tries) {
        TreeBlocks tree = GTTrees.get(TreeTypes.RUBBER);
        int trees = 0;
        for (int seed = 0; seed < tries; seed++) {
            boolean placed = GTTrees.TREES_ON_SURFACE.get().place(configuration, level, level.getChunkSource().getGenerator(),
                    RandomSource.create(seed), new BlockPos(0, level.getMinBuildHeight(), 0));
            if (!placed) continue;
            trees++;
            BlockPos log = null;
            for (BlockPos pos : BlockPos.betweenClosed(0, GROUND + 1, 0, 15, GROUND + 1, 15)) {
                if (tree.isTrunk(level.getBlockState(pos))) log = pos.immutable();
            }
            assertTrue(log != null, "Its lowest log is right above the ground");
            // Only the tree goes away, but what it has replaced comes back with the next layer.
            var cover = level.getBlockState(log.getX() == 0 ? log.east(8) : log.west(log.getX()));
            for (BlockPos pos : BlockPos.betweenClosed(log.offset(-2, 0, -2), log.offset(2, 11, 2))) {
                level.setBlock(pos, pos.getY() == GROUND + 1 && inChunk(pos) ? cover : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
        return trees;
    }

    private static boolean inChunk(BlockPos pos) {
        return pos.getX() >= 0 && pos.getX() < 16 && pos.getZ() >= 0 && pos.getZ() < 16;
    }

    private static Configuration configuration(MinecraftServer server, String path) {
        ConfiguredFeature<?, ?> feature = server.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE)
                .getOrThrow(ResourceKey.create(Registries.CONFIGURED_FEATURE, GregTech.id(path)));
        return (Configuration) feature.config();
    }

    /** The same trees, but in the biome of the test world. */
    private static Configuration here(ServerLevel level, Configuration configuration, int rarity) {
        return new Configuration(configuration.tree(), HolderSet.direct(level.getBiome(new BlockPos(8, GROUND, 8))), rarity);
    }

    private static void fill(ServerLevel level, Block ground) {
        clear(level);
        layer(level, GROUND, ground);
    }

    private static void layer(ServerLevel level, int y, Block block) {
        for (BlockPos pos : BlockPos.betweenClosed(0, y, 0, 15, y, 15)) {
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    private static void clear(ServerLevel level) {
        for (BlockPos pos : BlockPos.betweenClosed(-3, GROUND, -3, 18, GROUND + 14, 18)) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }
}
