package gregtech.worldgen;

import gregtech.ServerWorldExtension;
import gregtech.TerrainLevel;
import gregtech.block.litter.RockBlockEntity;
import gregtech.block.plant.GlowtusBlock;
import gregtech.material.ResourceNames;
import gregtech.registry.GTPlacedRocks;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** What lies on the ground and floats on the water, in chunks that the game itself generates. */
@ExtendWith({EphemeralTestServerProvider.class, ServerWorldExtension.class})
@Timeout(60)
class LitterGenerationTest {
    @Test
    void rocksAndSticksLieOnTheGround(MinecraftServer server) {
        ServerLevel level = TerrainLevel.create(server, "litter");
        try {
            ChunkPos forest = find(level, chunk -> isAll(level, chunk, Biomes.FOREST), 2);
            int sticks = 0;
            int plain = 0;
            int hints = 0;
            int wrong = 0;
            for (ChunkPos chunk : ChunkPos.rangeClosed(forest, 1).toList()) {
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
            // Nine chunks with six columns for sticks and two for rocks. Half and a third of those get one. One in 128 surfaces has a hint.
            assertTrue(sticks > 12 && sticks < 45, sticks + " sticks");
            assertTrue(plain < 15, plain + " plain rocks");
            assertTrue(hints > 15, hints + " hints");
            // Flint and meteorites.
            assertTrue(wrong < 10, wrong + " rocks say something else than the ground, and " + hints + " are right");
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
            for (ChunkPos chunk : ChunkPos.rangeClosed(find(level, chunk -> isAll(level, chunk, jungle), 1), 3).toList()) {
                level.getChunk(chunk.x, chunk.z);
                for (BlockPos pos : BlockPos.betweenClosed(chunk.getBlockAt(0, 60, 0), chunk.getBlockAt(15, 140, 15))) {
                    BlockState state = level.getBlockState(pos);
                    if (!(state.getBlock() instanceof GlowtusBlock)) continue;
                    assertTrue(state.canSurvive(level, pos));
                    found.add(state.getBlock());
                }
            }
            assertTrue(found.size() > 2, found.toString());
        } finally {
            TerrainLevel.close(level);
        }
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

    private static boolean isAll(ServerLevel level, ChunkPos chunk, ResourceKey<Biome> biome) {
        return level.getUncachedNoiseBiome(QuartPos.fromSection(chunk.x), QuartPos.fromBlock(80), QuartPos.fromSection(chunk.z)).is(biome);
    }
}
