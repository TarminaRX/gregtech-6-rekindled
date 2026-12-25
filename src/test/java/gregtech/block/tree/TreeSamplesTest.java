package gregtech.block.tree;

import com.google.gson.JsonObject;
import gregtech.TestLevels;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTTrees;
import gregtech.registry.GTTrees.TreeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Grows trees from the same random numbers and between the same obstacles as the original's own code did for the exporter. */
@ExtendWith(EphemeralTestServerProvider.class)
class TreeSamplesTest {
    /** The lowest log. Heights in the samples are those of the original's world. */
    private static final BlockPos ROOT = new BlockPos(-40, 150, -40);
    private static final int ROOT_HEIGHT = 70;
    private static final int RADIUS = 8;

    @Test
    void everyBlockIsWhereTheOriginalHasIt(MinecraftServer server) {
        List<JsonObject> samples = ReferenceRecipes.readMatching("tree-samples.json.gz", sample -> true);
        assertEquals(8 * 24, samples.size());
        server.submit(() -> {
            ServerLevel level = TestLevels.overworld(server);
            List<String> wrong = new ArrayList<>();
            for (JsonObject sample : samples) {
                TreeType type = TreeTypes.byName(sample.get("tree").getAsString());
                prepare(level, sample.getAsJsonObject("obstacles"));
                Map<BlockPos, BlockState> before = read(level);
                boolean grown = type.shape().grow(new GrowingSpace(level, ROOT), GTTrees.get(type), new LegacyRandomSource(sample.get("seed").getAsInt()));
                Map<String, String> changed = new TreeMap<>();
                read(level).forEach((pos, state) -> {
                    // Grass and snow in the air fall off as soon as something happens next to them, which the exporter's world does not tell them.
                    if (state != before.get(pos) && !state.isAir()) changed.put(nameOf(pos), describe(type, state));
                });
                Map<String, String> expected = expected(type, sample);
                if (grown != sample.get("grown").getAsBoolean() || !changed.equals(expected)) {
                    wrong.add(type.name() + " " + sample.get("seed") + ": " + firstDifference(expected, changed));
                }
            }
            clear(level);
            assertEquals(List.of(), wrong);
        }).join();
    }

    /** What the holes of healthy trees count. The numbers are from comments in the original. */
    @Test
    void holesKnowHowManyLeavesATreeHas(MinecraftServer server) {
        server.submit(() -> {
            ServerLevel level = TestLevels.overworld(server);
            Map<TreeHole, Integer> healthy = Map.of(TreeHole.MAPLE, 306, TreeHole.RAINBOWOOD, 271);
            healthy.forEach((kind, leaves) -> {
                for (int seed = 0; seed < 10; seed++) {
                    prepare(level, new JsonObject());
                    TreeBlocks tree = GTTrees.get(kind.tree());
                    assertTrue(kind.tree().shape().grow(new GrowingSpace(level, ROOT), tree, new LegacyRandomSource(seed)));
                    assertEquals(leaves, kind.countLeaves(level, ROOT));
                    assertEquals(leaves, kind.countLeaves(level, ROOT.above()));
                }
            });
            clear(level);
        }).join();
    }

    private static Map<String, String> expected(TreeType type, JsonObject sample) {
        Map<String, String> expected = new TreeMap<>();
        TreeType.Originals old = type.originals();
        Map<String, String> names = Map.of(old.leaves() + ":" + (old.foliageKind() + 8), "leaves", old.log() + ":" + old.logKind(), "log", "minecraft:dirt:2", "podzol");
        sample.getAsJsonObject("changed").asMap().forEach((place, block) -> {
            // Grass below the lowest log becomes dirt in the exporter's world, because the log tells it to. That is up to vanilla here.
            if (place.equals("0 69 0") && block.getAsString().equals("minecraft:dirt:0")) return;
            String[] xyz = place.split(" ");
            expected.put(xyz[0] + " " + (Integer.parseInt(xyz[1]) - ROOT_HEIGHT) + " " + xyz[2], names.getOrDefault(block.getAsString(), block.getAsString()));
        });
        return expected;
    }

    private static String describe(TreeType type, BlockState state) {
        TreeBlocks blocks = GTTrees.get(type);
        if (state.equals(blocks.leaves().get().defaultBlockState())) return "leaves";
        if (state.equals(blocks.log().get().defaultBlockState())) return "log";
        return state.is(Blocks.PODZOL) ? "podzol" : state.toString();
    }

    private static String firstDifference(Map<String, String> expected, Map<String, String> actual) {
        TreeSet<String> places = new TreeSet<>(expected.keySet());
        places.addAll(actual.keySet());
        return expected.size() + " blocks and " + actual.size() + ", first " + places.stream()
                .filter(place -> !String.valueOf(expected.get(place)).equals(actual.get(place)))
                .findFirst().map(place -> place + ": " + expected.get(place) + " was " + actual.get(place)).orElse("only the result");
    }

    /** Grass on dirt, like in the exporter's world. */
    private static void prepare(ServerLevel level, JsonObject obstacles) {
        clear(level);
        for (int x = -RADIUS; x < RADIUS; x++) {
            for (int z = -RADIUS; z < RADIUS; z++) {
                for (int y = -10; y < 0; y++) set(level, ROOT.offset(x, y, z), y == -1 ? Blocks.GRASS_BLOCK : Blocks.DIRT);
            }
        }
        obstacles.asMap().forEach((place, block) -> {
            String[] xyz = place.split(" ");
            set(level, ROOT.offset(Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2])), switch (block.getAsString()) {
                case "stone" -> Blocks.STONE;
                case "glass" -> Blocks.GLASS;
                case "leaves" -> Blocks.OAK_LEAVES;
                case "tallgrass" -> Blocks.SHORT_GRASS;
                case "water" -> Blocks.WATER;
                case "snow_layer" -> Blocks.SNOW;
                case "air" -> Blocks.AIR;
                case "dirt" -> Blocks.DIRT;
                case "sand" -> Blocks.SAND;
                default -> throw new AssertionError(block);
            });
        });
    }

    private static void set(ServerLevel level, BlockPos pos, Block block) {
        BlockState state = block.defaultBlockState();
        level.setBlock(pos, state.trySetValue(LeavesBlock.PERSISTENT, true), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private static Map<BlockPos, BlockState> read(ServerLevel level) {
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        for (BlockPos pos : space()) blocks.put(pos.immutable(), level.getBlockState(pos));
        return blocks;
    }

    private static void clear(ServerLevel level) {
        for (BlockPos pos : space()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        level.getBlockTicks().clearArea(BoundingBox.fromCorners(ROOT.offset(-RADIUS, -10, -RADIUS), ROOT.offset(RADIUS, 24, RADIUS)));
    }

    private static Iterable<BlockPos> space() {
        return BlockPos.betweenClosed(ROOT.offset(-RADIUS, -10, -RADIUS), ROOT.offset(RADIUS, 24, RADIUS));
    }

    private static String nameOf(BlockPos pos) {
        return pos.getX() - ROOT.getX() + " " + (pos.getY() - ROOT.getY()) + " " + (pos.getZ() - ROOT.getZ());
    }
}
