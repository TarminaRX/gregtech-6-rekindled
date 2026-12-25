package gregexport.worldgen;

import gregapi.data.CS;
import gregapi.data.CS.BlocksGT;
import gregapi.util.ST;
import gregapi.worldgen.WorldgenObject;
import gregapi.worldgen.WorldgenOnSurface;
import gregexport.Json;
import gregexport.OutputFolder;
import net.minecraft.block.Block;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.TreeMap;
import java.util.Map;

/**
 * Writes tree-samples.json.gz, dead-log-samples.json.gz and tree-biomes.json: what the original's own code makes of trees
 * and dead logs in a chunk that exists only in memory, and which biomes each of them likes.
 *
 * <p>Rubber trees are left out, because their holes need block entities.
 */
public final class TreeSamples {
	private TreeSamples() {}

	private static final int GROUND = 69, MIDDLE = 8, SEEDS = 12, OBSTACLES = 60;
	private static final String[] TREES = {"rubber", "maple", "willow", "blue_mahoe", "hazel", "cinnamon", "coconut", "rainbowood"};
	/** What lies on the ground, and what is above it. The two of water have their surface where it is in a swamp. */
	private static final String[][] LOG_SITES = {
		{"grass", "air"}, {"dirt", "air"}, {"sand", "air"}, {"farmland", "air"}, {"stone", "air"}, {"snow", "air"}, {"gravel", "air"},
		{"grass", "snow_layer"}, {"snow", "snow_layer"}, {"stone", "snow_layer"}, {"grass", "tallgrass"}, {"sand", "tallgrass"}, {"dirt", "leaves"}};

	public static void export(OutputFolder output) throws IOException {
		List<Json.Fields> trees = new ArrayList<>();
		for (int kind = 1; kind < TREES.length; kind++) for (int seed = 0; seed < 2 * SEEDS; seed++) trees.add(tree(TREES[kind], BlocksGT.Saplings_AB, kind, seed));
		for (int seed = 0; seed < 2 * SEEDS; seed++) trees.add(tree("blue_spruce", BlocksGT.Saplings_CD, 0, seed));
		output.writeArray("tree-samples.json.gz", trees);

		List<Json.Fields> logs = new ArrayList<>(), biomes = new ArrayList<>();
		for (WorldgenObject generator : CS.GEN_OVERWORLD) {
			if (generator.mName.startsWith("log.")) logs.addAll(logs((WorldgenOnSurface)generator));
			if (generator.mName.startsWith("log.") || generator.mName.startsWith("tree.")) biomes.add(biomes((WorldgenOnSurface)generator));
		}
		output.writeArray("dead-log-samples.json.gz", logs);
		output.writeArray("tree-biomes.json", biomes);
	}

	/** Later seeds have obstacles all around, and holes and rocks in the ground. */
	private static Json.Fields tree(String name, Block sapling, int kind, int seed) {
		SampleWorld world = world("grass", "air", GROUND);
		Map<String, String> obstacles = new TreeMap<>();
		if (seed >= SEEDS) {
			Random random = new Random(1000 + seed);
			String[] things = {"stone", "glass", "leaves", "tallgrass", "water", "snow_layer"}, soils = {"stone", "air", "dirt", "sand"};
			for (int i = 0; i < OBSTACLES; i++) {
				int x = random.nextInt(13) - 6, y = random.nextInt(18) + 1, z = random.nextInt(13) - 6;
				put(world, obstacles, x, y, z, things[random.nextInt(things.length)]);
				x = random.nextInt(13) - 6;
				z = random.nextInt(13) - 6;
				if (x != 0 || z != 0) put(world, obstacles, x, -1 - random.nextInt(3), z, soils[random.nextInt(soils.length)]);
				x = random.nextInt(13) - 6;
				z = random.nextInt(13) - 6;
				if (x != 0 || z != 0) put(world, obstacles, x, 0, z, things[random.nextInt(things.length)]);
			}
		}
		Map<String, String> before = blocks(world);
		boolean grown = grow(sapling, world, (byte)kind, new Random(seed));
		return Json.fields().with("tree", name).with("seed", seed).with("obstacles", obstacles).with("grown", grown).with("changed", changes(before, blocks(world)));
	}

	/** The class of saplings mentions one of another mod, so it cannot be named here. */
	private static boolean grow(Block sapling, World world, byte kind, Random random) {
		try {
			return (Boolean)sapling.getClass().getMethod("grow", World.class, int.class, int.class, int.class, byte.class, Random.class)
				.invoke(sapling, world, MIDDLE, GROUND + 1, MIDDLE, kind, random);
		} catch (ReflectiveOperationException error) {
			throw new IllegalStateException("Cannot grow " + sapling, error);
		}
	}

	private static void put(SampleWorld world, Map<String, String> obstacles, int x, int y, int z, String block) {
		world.func_147465_d(MIDDLE + x, GROUND + 1 + y, MIDDLE + z, block(block), 0, 2);
		obstacles.put(x + " " + y + " " + z, block);
	}

	private static List<Json.Fields> logs(WorldgenOnSurface generator) {
		List<Json.Fields> samples = new ArrayList<>();
		for (String[] site : LOG_SITES) for (int seed = 0; seed < SEEDS; seed++) samples.add(log(generator, world(site[0], site[1], GROUND), site[0], site[1], GROUND, seed));
		// Water of different depths up to the height of the sea, and none at all.
		for (int surface = 60; surface <= 62; surface++) for (int seed = 0; seed < SEEDS; seed++) samples.add(log(generator, world("water", "air", surface), "water", "air", surface, seed));
		return samples;
	}

	private static Json.Fields log(WorldgenOnSurface generator, SampleWorld world, String ground, String cover, int height, int seed) {
		Map<String, String> before = blocks(world);
		boolean placed = generator.tryPlaceStuff(world, MIDDLE, height, MIDDLE, new Random(seed), block(ground));
		return Json.fields().with("log", generator.mName).with("seed", seed).with("ground", ground).with("cover", cover).with("height", height)
			.with("placed", placed).with("changed", changes(before, blocks(world)));
	}

	private static Json.Fields biomes(WorldgenOnSurface generator) {
		List<String> liked = new ArrayList<>(), spoiled = new ArrayList<>();
		for (BiomeGenBase biome : BiomeGenBase.func_150565_n()) if (biome != null) {
			if (generates(generator, Collections.singleton(biome.field_76791_y))) liked.add(biome.field_76791_y);
		}
		// Some trees do not grow if there is another biome in the chunk, however much they like the first one.
		if (!liked.isEmpty()) for (BiomeGenBase biome : BiomeGenBase.func_150565_n()) if (biome != null) {
			java.util.Set<String> both = new java.util.LinkedHashSet<>();
			both.add(liked.get(0));
			both.add(biome.field_76791_y);
			if (!generates(generator, both)) spoiled.add(biome.field_76791_y);
		}
		return Json.fields().with("name", generator.mName).with("probability", generator.mProbability).with("amount", generator.mAmount).with("biomes", liked).with("spoiledBy", spoiled);
	}

	private static boolean generates(WorldgenOnSurface generator, java.util.Set<String> biomes) {
		// This random never hits the one in 8192 chunks where rainbowood grows anyway.
		return generator.canGenerate(world("grass", "air", GROUND), null, 0, 1600, 1600, 1615, 1615, new Random(1), null, biomes) > 0;
	}

	/** Dirt with one layer of something else on top, and something above that. */
	private static SampleWorld world(String ground, String cover, int height) {
		SampleChunk chunk = SampleChunk.create(BiomeGenBase.field_76772_c, block("air"), block("air"));
		for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
			for (int y = height - 10; y < height; y++) chunk.set(x, y, z, block("dirt"), 0);
			chunk.set(x, height, z, block(ground), 0);
			chunk.set(x, height + 1, z, block(cover), 0);
		}
		return SampleWorld.create(0, 0, chunk);
	}

	private static Block block(String name) {
		return SampleChunk.vanilla(name);
	}

	/** Every block by its place, seen from the middle right above the ground. */
	private static Map<String, String> blocks(SampleWorld world) {
		Map<String, String> blocks = new TreeMap<>();
		for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = 45; y < SampleChunk.HEIGHT; y++)
			blocks.put((x - MIDDLE) + " " + y + " " + (z - MIDDLE), ST.regName(world.func_147439_a(x, y, z)) + ":" + world.func_72805_g(x, y, z));
		return blocks;
	}

	/** Only what is different now, with real heights. */
	private static Map<String, String> changes(Map<String, String> before, Map<String, String> after) {
		Map<String, String> changes = new TreeMap<>();
		for (Map.Entry<String, String> block : after.entrySet()) if (!block.getValue().equals(before.get(block.getKey()))) changes.put(block.getKey(), block.getValue());
		return changes;
	}
}
