package gregexport.worldgen;

import gregapi.block.IBlockPlacable;
import gregapi.code.ItemStackContainer;
import gregapi.data.CS;
import gregapi.data.CS.BlocksGT;
import gregapi.oredict.OreDictMaterial;
import gregapi.worldgen.GT6WorldGenerator;
import gregapi.worldgen.StoneLayer;
import gregapi.worldgen.WorldgenObject;
import gregapi.worldgen.WorldgenOresLarge;
import gregapi.worldgen.WorldgenOresSmall;
import gregexport.Json;
import gregexport.OutputFolder;
import gregtech.worldgen.WorldgenStoneLayers;
import gregtech.worldgen.nether.WorldgenNetherQuartz;
import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static gregexport.worldgen.SampleChunk.vanilla;

/**
 * Lets the original ore generators fill chunks that exist only in memory, and writes down where everything went.
 *
 * <p>Ports can be compared with that block by block. It changes the mod's data, so it has to run last. Rocks lying on
 * the ground and other decorations are left out.
 */
public final class WorldgenSamples {
	private WorldgenSamples() {}

	private static final long[] SEEDS = {42, -7, 1234567890123L};
	private static final int[][] CHUNKS = {{1, 1}, {-20, 37}, {5, -6}};

	public static void export(OutputFolder output) throws IOException {
		CS.ERR = new FailingStream();
		SmallOreDropSamples.export(output, CS.GEN_GT);
		recordOres(BlocksGT.stoneToNormalOres, "normal");
		recordOres(BlocksGT.stoneToSmallOres, "small");
		for (StoneLayer layer : StoneLayer.LAYERS) recordOres(layer);
		recordOres(StoneLayer.DEEPSLATE);

		BiomeGenBase[] biomes = {BiomeGenBase.field_76769_d, BiomeGenBase.field_76770_e, BiomeGenBase.field_76774_n};
		List<Json.Fields> samples = new ArrayList<>();
		for (int i = 0; i < SEEDS.length; i++) for (int[] chunk : CHUNKS) {
			samples.add(sample("overworld", 0, CS.GEN_GT, null, SEEDS[i], chunk, SampleChunk.create(biomes[i], vanilla("stone"),
				vanilla("gravel"), vanilla("sandstone"), vanilla("cobblestone"), vanilla("iron_ore"), vanilla("dirt"), vanilla("mossy_cobblestone"), vanilla("sand"))));
			samples.add(sample("overworldWithoutLayers", 0, CS.GEN_OVERWORLD, CS.ORE_OVERWORLD, SEEDS[i], chunk, SampleChunk.create(biomes[i], vanilla("stone"), vanilla("gravel"), vanilla("dirt"))));
			samples.add(sample("nether", -1, CS.GEN_NETHER, CS.ORE_NETHER, SEEDS[i], chunk, SampleChunk.create(BiomeGenBase.field_76778_j, vanilla("netherrack"), vanilla("gravel"), vanilla("soul_sand"))));
			samples.add(sample("end", 1, CS.GEN_END, CS.ORE_END, SEEDS[i], chunk, SampleChunk.create(BiomeGenBase.field_76779_k, vanilla("end_stone"), vanilla("obsidian"), vanilla("end_stone"))));
		}
		output.writeArray("worldgen-samples.json.gz", samples);
	}

	private static Json.Fields sample(String name, int dimension, List<WorldgenObject> normal, List<WorldgenObject> large, long seed, int[] position, SampleChunk chunk) {
		SampleWorld world = SampleWorld.create(seed, dimension, chunk);
		// The original picks random gems with a generator that no world seed controls.
		CS.RNGSUS.setSeed(seed);
		new GT6WorldGenerator.WorldGenContainer(oresOnly(normal), withoutRocks(large), dimension, world, position[0] << 4, position[1] << 4).run();
		return Json.fields()
			.with("name", name)
			.with("seed", seed)
			.with("chunkX", position[0])
			.with("chunkZ", position[1])
			.with("biome", chunk.func_76591_a(0, 0, null).field_76791_y)
			.with("height", SampleChunk.HEIGHT)
			.with("ores", world.placed())
			.with("columns", chunk.columns());
	}

	private static List<WorldgenObject> oresOnly(List<WorldgenObject> generators) {
		List<WorldgenObject> ores = new ArrayList<>();
		for (WorldgenObject generator : generators)
			if (generator instanceof WorldgenOresSmall || generator instanceof WorldgenStoneLayers || generator instanceof WorldgenNetherQuartz) ores.add(generator);
		return ores;
	}

	private static List<WorldgenObject> withoutRocks(List<WorldgenObject> veins) {
		if (veins != null) for (WorldgenObject vein : veins) Instances.setField(WorldgenOresLarge.class, vein, "mIndicatorRocks", false);
		return veins;
	}

	private static void recordOres(StoneLayer layer) {
		if (layer.mOre != null) layer.mOre = new OreRecorder("normal");
		if (layer.mOreSmall != null) layer.mOreSmall = new OreRecorder("small");
	}

	private static void recordOres(Map<ItemStackContainer, IBlockPlacable> ores, String size) {
		for (Map.Entry<ItemStackContainer, IBlockPlacable> entry : ores.entrySet()) entry.setValue(new OreRecorder(size));
	}

	/** The original catches all errors of world generators and prints them here. That must not go unnoticed. */
	private static final class FailingStream extends PrintStream {
		FailingStream() {
			super(new ByteArrayOutputStream());
		}

		@Override
		public void println(Object message) {
			if (message instanceof Throwable) throw new IllegalStateException((Throwable)message);
			throw new IllegalStateException(String.valueOf(message));
		}
	}

	/** Stands in for the ore blocks, which would need block entities. */
	private static final class OreRecorder implements IBlockPlacable {
		private static final Block PLACEHOLDER = vanilla("sponge");

		private final String size;

		OreRecorder(String size) {
			this.size = size;
		}

		@Override
		public boolean placeBlock(World world, int x, int y, int z, byte side, short material, NBTTagCompound nbt, boolean update, boolean force) {
			((SampleWorld)world).place(x, y, z, size + " " + OreDictMaterial.MATERIAL_ARRAY[material].mNameInternal, PLACEHOLDER);
			return true;
		}
	}
}
