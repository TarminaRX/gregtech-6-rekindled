package gregtech.worldgen;

import com.google.gson.JsonObject;
import gregtech.TestLevels;
import gregtech.block.tree.DeadWood;
import gregtech.block.tree.TreeBeamBlock;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTWoods;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lays logs with the same random numbers as the original's own code did for the exporter. */
@ExtendWith(EphemeralTestServerProvider.class)
class DeadLogsTest {
    private static final Map<String, DeadWood> WOODS = Map.of("log.dry", DeadWood.DEAD, "log.rotten", DeadWood.ROTTEN,
            "log.mossy", DeadWood.MOSSY, "log.frozen", DeadWood.FROZEN);
    /** The middle of a chunk that no other test uses. */
    private static final BlockPos MIDDLE = new BlockPos(168, 0, 168);
    private static final int LOWEST = 45;
    private static final int HIGHEST = 80;

    @Test
    void everyBlockIsWhereTheOriginalHasIt(MinecraftServer server) {
        List<JsonObject> samples = ReferenceRecipes.readMatching("dead-log-samples.json.gz", sample -> true);
        assertEquals(4 * 16 * 12, samples.size());
        server.submit(() -> {
            ServerLevel level = TestLevels.overworld(server);
            List<String> wrong = new ArrayList<>();
            for (JsonObject sample : samples) {
                DeadWood wood = WOODS.get(sample.get("log").getAsString());
                int height = sample.get("height").getAsInt();
                fill(level, blockOf(sample.get("ground").getAsString()), blockOf(sample.get("cover").getAsString()), height, 3);
                Map<BlockPos, BlockState> before = read(level);
                boolean placed = DeadLogsFeature.placeOn(level, MIDDLE.atY(height), wood, new LegacyRandomSource(sample.get("seed").getAsInt()));
                Map<String, String> changed = new TreeMap<>();
                read(level).forEach((pos, state) -> {
                    if (state != before.get(pos)) changed.put(pos.getX() - MIDDLE.getX() + " " + pos.getY() + " " + (pos.getZ() - MIDDLE.getZ()), describe(wood, state));
                });
                Map<String, String> expected = new TreeMap<>();
                sample.getAsJsonObject("changed").asMap().forEach((place, block) -> expected.put(place, block.getAsString()));
                // The log makes dirt of the grass below it. That is up to vanilla here.
                expected.values().removeIf(block -> block.equals("minecraft:dirt:0"));
                if (placed != sample.get("placed").getAsBoolean() || !changed.equals(expected)) wrong.add(sample + " was " + changed);
            }
            clear(level);
            assertEquals(List.of(), wrong.subList(0, Math.min(3, wrong.size())), wrong.size() + " are wrong");
        }).join();
    }

    /** With everything around it: the right biome, the search for the ground and the original's rarity. */
    @Test
    void oneInSoManyChunksGetsALog(MinecraftServer server) {
        server.submit(() -> {
            ServerLevel level = TestLevels.overworld(server);
            Map<DeadWood, Integer> rarities = Map.of(DeadWood.DEAD, 8, DeadWood.ROTTEN, 3, DeadWood.MOSSY, 8, DeadWood.FROZEN, 8);
            rarities.forEach((wood, rarity) -> {
                assertEquals(rarity, wood.rarity());
                Block cover = wood == DeadWood.FROZEN ? Blocks.SNOW : Blocks.AIR;
                fill(level, Blocks.GRASS_BLOCK, cover, 70, 8);
                assertEquals(0, logsIn(level, new DeadLogsFeature.Configuration(wood, HolderSet.empty(), 1), 20));
                HolderSet<Biome> here = HolderSet.direct(level.getBiome(MIDDLE.atY(70)));
                double rate = logsIn(level, new DeadLogsFeature.Configuration(wood, here, rarity), 1500) / 1500.0;
                assertEquals(1.0 / rarity, rate, 0.04, wood.toString());
                assertEquals(0, logsOn(level, wood, here, Blocks.STONE, cover, 70));
                assertEquals(0, logsOn(level, wood, here, Blocks.FARMLAND, cover, 70));
                assertEquals(0, logsOn(level, wood, here, Blocks.GRASS_BLOCK, cover, 60), "Below the sea");
                assertEquals(wood == DeadWood.ROTTEN ? 20 : 0, logsOn(level, wood, here, Blocks.WATER, Blocks.AIR, 62));
            });
            clear(level);
        }).join();
    }

    private static int logsOn(ServerLevel level, DeadWood wood, HolderSet<Biome> here, Block ground, Block cover, int height) {
        clear(level);
        fill(level, ground, cover, height, 8);
        return logsIn(level, new DeadLogsFeature.Configuration(wood, here, 1), 20);
    }

    private static int logsIn(ServerLevel level, DeadLogsFeature.Configuration configuration, int tries) {
        int logs = 0;
        BlockPos chunk = new BlockPos(MIDDLE.getX() - 8, level.getMinBuildHeight(), MIDDLE.getZ() - 8);
        for (int seed = 0; seed < tries; seed++) {
            Map<BlockPos, BlockState> replaced = new HashMap<>();
            if (!GTWoods.DEAD_LOGS_ON_SURFACE.get().place(configuration, level, level.getChunkSource().getGenerator(), RandomSource.create(seed), chunk)) continue;
            logs++;
            // Everything comes back, so that logs do not lie on logs.
            BlockState above = level.getBlockState(MIDDLE.atY(75));
            for (BlockPos pos : BlockPos.betweenClosed(chunk.offset(-2, 59 - chunk.getY(), -2), chunk.offset(17, 77 - chunk.getY(), 17))) {
                BlockState state = level.getBlockState(pos);
                if (state.getBlock() instanceof TreeBeamBlock || state.is(Blocks.RED_MUSHROOM) || state.is(Blocks.BROWN_MUSHROOM)) replaced.put(pos.immutable(), above);
            }
            assertTrue(replaced.size() >= 3 && replaced.size() <= 8, replaced.toString());
            replaced.forEach((pos, air) -> level.setBlock(pos, original(level, pos, replaced), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
        }
        return logs;
    }

    /** What a neighbour in the same layer still has. */
    private static BlockState original(ServerLevel level, BlockPos pos, Map<BlockPos, BlockState> replaced) {
        if (!isInChunk(pos)) return Blocks.AIR.defaultBlockState();
        for (int x = MIDDLE.getX() - 8; x < MIDDLE.getX() + 8; x++) {
            BlockPos neighbour = new BlockPos(x, pos.getY(), pos.getZ());
            if (!replaced.containsKey(neighbour)) return level.getBlockState(neighbour);
        }
        throw new AssertionError("Nothing is left");
    }

    private static boolean isInChunk(BlockPos pos) {
        return pos.getX() >= MIDDLE.getX() - 8 && pos.getX() < MIDDLE.getX() + 8 && pos.getZ() >= MIDDLE.getZ() - 8 && pos.getZ() < MIDDLE.getZ() + 8;
    }

    private static String describe(DeadWood wood, BlockState state) {
        for (GTWoods.DeadLog log : GTWoods.deadLogs()) {
            if (!state.is(log.block().get())) continue;
            if (state.getValue(TreeBeamBlock.SEAMLESS) || log.isFireproof() || log.wood() != wood) return state.toString();
            int direction = switch (state.getValue(RotatedPillarBlock.AXIS)) {
                case Y -> 0;
                case X -> 4;
                case Z -> 8;
            };
            return DeadWood.ORIGINAL_LOG + ":" + (wood.originalKind() + direction);
        }
        return state.is(Blocks.RED_MUSHROOM) ? "minecraft:red_mushroom:0" : state.is(Blocks.BROWN_MUSHROOM) ? "minecraft:brown_mushroom:0" : state.toString();
    }

    private static Block blockOf(String oldName) {
        return switch (oldName) {
            case "air" -> Blocks.AIR;
            case "grass" -> Blocks.GRASS_BLOCK;
            case "dirt" -> Blocks.DIRT;
            case "sand" -> Blocks.SAND;
            case "farmland" -> Blocks.FARMLAND;
            case "stone" -> Blocks.STONE;
            case "snow" -> Blocks.SNOW_BLOCK;
            case "gravel" -> Blocks.GRAVEL;
            case "snow_layer" -> Blocks.SNOW;
            case "tallgrass" -> Blocks.SHORT_GRASS;
            case "leaves" -> Blocks.OAK_LEAVES;
            case "water" -> Blocks.WATER;
            default -> throw new AssertionError(oldName);
        };
    }

    private static void fill(ServerLevel level, Block ground, Block cover, int height, int radius) {
        clear(level);
        for (BlockPos pos : BlockPos.betweenClosed(MIDDLE.offset(-radius, height - 10, -radius), MIDDLE.offset(radius - 1, height + 1, radius - 1))) {
            Block block = pos.getY() == height ? ground : pos.getY() > height ? cover : Blocks.DIRT;
            level.setBlock(pos, block.defaultBlockState().trySetValue(LeavesBlock.PERSISTENT, true), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    private static Map<BlockPos, BlockState> read(ServerLevel level) {
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(MIDDLE.offset(-3, LOWEST, -3), MIDDLE.offset(3, HIGHEST, 3))) blocks.put(pos.immutable(), level.getBlockState(pos));
        return blocks;
    }

    private static void clear(ServerLevel level) {
        for (BlockPos pos : BlockPos.betweenClosed(MIDDLE.offset(-10, LOWEST, -10), MIDDLE.offset(10, HIGHEST, 10))) {
            if (!level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }
}
