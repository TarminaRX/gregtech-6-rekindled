package gregexport.bees;

import gregapi.block.multitileentity.MultiTileEntityRegistry;
import gregapi.data.CS;
import gregapi.item.bumble.IItemBumbleBee;
import gregapi.item.bumble.IItemBumbleBee.Util;
import gregapi.util.ST;
import gregapi.util.WD;
import gregexport.Json;
import gregexport.OutputFolder;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.IChunkProvider;
import sun.misc.Unsafe;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Writes bee-samples.json.gz: what the original's own code makes of bumblebees. Genes of wild ones and of their children,
 * what two kinds have together, mutations, and whole lives in both kinds of bumbliaries, tick by tick.
 *
 * <p>The seed of every sample is that of the random numbers, so the port can draw the same ones.
 */
public final class BeeSamples {
	private BeeSamples() {}

	private static final int WILD = 600, CHILDREN = 600, LIVES = 80, TICKS = 24000, MUTATION_SEEDS = 4;
	private static final int[] GROUPS = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 100, 101, 102, 103, 104, 105, 200, 201, 202, 203};
	private static final int SIMPLE = 32741, ADVANCED = 32007;
	private static final int[] STAGES = {0, 1, 2, 4, 5, 6, 7, 9};
	/** Not the End, which some bees like so much that they need no flowers. */
	private static final BiomeGenBase[] BIOMES = {BiomeGenBase.field_76772_c, BiomeGenBase.field_76769_d, BiomeGenBase.field_76782_w, BiomeGenBase.field_76774_n,
		BiomeGenBase.field_76778_j, BiomeGenBase.field_76768_g, BiomeGenBase.field_150589_Z, BiomeGenBase.field_76780_h};

	/** One bumbliary, the weather, and the same block everywhere else. */
	private static final class BeeWorld extends World {
		private boolean sky, fed;
		private BiomeGenBase biome;
		private TileEntity hive;
		private int royal, tick, stings;

		private BeeWorld() {
			super(null, null, (net.minecraft.world.WorldSettings)null, null, null);
		}

		private Block flower() {
			if (!fed) return CS.NB;
			ItemStack queen = ((IInventory)hive).func_70301_a(royal);
			if (queen == null) return CS.NB;
			switch (queen.func_77960_j() / 100) {
				case 1: return vanilla("water");
				case 3: case 200: return vanilla("nether_wart");
				case 4: case 202: return vanilla("dragon_egg");
				case 5: case 203: return vanilla("stone");
				case 6: return vanilla("cocoa");
				case 7: case 201: return vanilla("ice");
				case 8: return vanilla("mycelium");
				case 9: case 105: return vanilla("cactus");
				case 100: return vanilla("clay");
				case 103: return vanilla("soul_sand");
				case 2: case 101: return CS.NB;
				default: return vanilla("double_plant");
			}
		}

		@Override public Block func_147439_a(int x, int y, int z) {return flower();}
		@Override public int func_72805_g(int x, int y, int z) {return 0;}
		@Override public TileEntity func_147438_o(int x, int y, int z) {return null;}
		@Override public boolean func_72899_e(int x, int y, int z) {return true;}
		@Override public BiomeGenBase func_72807_a(int x, int z) {return biome;}
		@Override public int func_72874_g(int x, int z) {return sky ? 0 : 200;}
		@Override public boolean func_72935_r() {return tick / 1500 % 2 == 0;}
		@Override public boolean func_72896_J() {return tick / 700 % 3 == 0;}
		@Override public boolean func_72911_I() {return tick / 700 % 6 == 0;}
		@Override protected IChunkProvider func_72970_h() {return null;}
		@Override protected int func_152379_p() {return 0;}
		@Override public Entity func_73045_a(int id) {return null;}

		@Override
		@SuppressWarnings("rawtypes")
		public List func_72872_a(Class type, AxisAlignedBB box) {
			stings++;
			return Collections.emptyList();
		}
	}

	private static Block vanilla(String name) {
		return Block.func_149684_b("minecraft:" + name);
	}

	public static void export(OutputFolder output) throws IOException {
		long time = CS.SERVER_TIME;
		List<Json.Fields> samples = new ArrayList<>();
		for (int seed = 0; seed < WILD; seed++) samples.add(wild(seed));
		for (int seed = 0; seed < CHILDREN; seed++) samples.add(child(seed));
		for (int a : kinds()) samples.add(combinations(a));
		for (int kind : kinds()) samples.add(kind(kind));
		for (int seed = 0; seed < LIVES; seed++) samples.add(life(seed));
		CS.SERVER_TIME = time;
		output.writeArray("bee-samples.json.gz", samples);
	}

	private static List<Integer> kinds() {
		List<Integer> kinds = new ArrayList<>();
		for (int group : GROUPS) for (int level = 0; level < 4; level++) kinds.add(group * 100 + level * 10);
		return kinds;
	}

	private static IItemBumbleBee bees() {
		return (IItemBumbleBee)CS.ItemsGT.BUMBLEBEES;
	}

	private static ItemStack bee(int number) {
		return ST.make(CS.ItemsGT.BUMBLEBEES, 1, number);
	}

	private static NBTTagCompound genes(BiomeGenBase biome, boolean sky, long seed) {
		return Util.getBumbleGenes(WD.envTemp(biome), biome, sky, new Random(seed));
	}

	private static Json.Fields wild(int seed) {
		BiomeGenBase biome = BIOMES[seed % BIOMES.length];
		boolean sky = seed % 3 != 0;
		Json.Fields sample = Json.fields().with("sample", "wild").with("seed", seed).with("temperature", WD.envTemp(biome)).with("rainfall", biome.field_76751_G).with("sky", sky);
		if (seed % 2 == 0) {
			boolean dry = CS.BIOMES_DESERT.contains(biome.field_76791_y) || CS.BIOMES_MESA.contains(biome.field_76791_y);
			return sample.with("day", !dry).with("night", dry).with("genes", text(genes(biome, sky, seed)));
		}
		boolean day = seed % 8 < 4, night = seed % 16 < 8;
		return sample.with("day", day).with("night", night).with("genes", text(Util.getBumbleGenes(WD.envTemp(biome), biome, sky, day, night, new Random(seed))));
	}

	private static Json.Fields child(int seed) {
		ItemStack princess = Util.setBumbleTag(bee(1), genes(BIOMES[seed % BIOMES.length], seed % 2 == 0, seed));
		ItemStack drone = Util.setBumbleTag(bee(0), genes(BIOMES[seed / 3 % BIOMES.length], seed % 5 == 0, seed + 100000));
		return Json.fields().with("sample", "child").with("seed", seed).with("princess", text(Util.getBumbleTag(princess))).with("drone", text(Util.getBumbleTag(drone)))
			.with("genes", text(Util.getBumbleGenes(princess, drone, new Random(seed))));
	}

	/** Children of one kind and every other. */
	private static Json.Fields combinations(int a) {
		StringBuilder children = new StringBuilder();
		for (int b : kinds()) for (int type = 0; type < 2; type++) {
			ItemStack child = bees().bumbleCombine(bee(a + 2), (short)(a + 2), bee(b), (short)b, (byte)type, new Random(0));
			children.append(children.length() == 0 ? "" : " ").append(ST.meta_(child));
		}
		return Json.fields().with("sample", "combinations").with("kind", a).with("children", children.toString());
	}

	/** What becomes of a kind in all of its stages, what it makes and what it mutates into. */
	private static Json.Fields kind(int kind) {
		StringBuilder scanned = new StringBuilder(), dead = new StringBuilder(), crowned = new StringBuilder(), mutated = new StringBuilder();
		for (int stage : STAGES) {
			ItemStack bee = bee(kind + stage);
			scanned.append(ST.meta_(bees().bumbleScan(bee))).append(' ');
			dead.append(ST.meta_(bees().bumbleKill(bee))).append(' ');
			crowned.append(ST.meta_(bees().bumbleCrown(bee))).append(' ');
			for (int seed = 0; seed < MUTATION_SEEDS; seed++) mutated.append(ST.meta_(bees().bumbleMutate(bee, (short)(kind + stage), new Random(seed)))).append(' ');
		}
		return Json.fields().with("sample", "kind").with("kind", kind).with("scanned", scanned.toString().trim()).with("dead", dead.toString().trim())
			.with("crowned", crowned.toString().trim()).with("mutated", mutated.toString().trim())
			.with("mutationChance", bees().bumbleMutateChance(bee(kind), (short)kind))
			.with("productChance", bees().bumbleProductChance(bee(kind), (short)kind, 0))
			.with("product", (int)ST.meta_(bees().bumbleProductStack(bee(kind), (short)kind, 1, 0)));
	}

	/** A princess and some drones move in, and nobody disturbs them. */
	private static Json.Fields life(int seed) {
		Random random = new Random(seed);
		boolean advanced = seed % 2 == 1;
		int royal = advanced ? 7 : 13, drone = advanced ? 12 : 22;
		int[] others = advanced ? new int[] {1, 2, 3, 6, 8, 11, 13} : new int[] {3, 4, 5, 12, 14, 21, 23};
		BeeWorld world = emptyWorld();
		world.biome = BIOMES[random.nextInt(BIOMES.length)];
		world.sky = random.nextBoolean();
		world.fed = random.nextInt(5) != 0;
		world.royal = royal;
		TileEntity hive = MultiTileEntityRegistry.getRegistry("gt.multitileentity").getNewTileEntity(advanced ? ADVANCED : SIMPLE);
		hive.func_145834_a(world);
		hive.field_145848_d = 64;
		world.hive = hive;

		List<Integer> kinds = kinds();
		int kind = kinds.get(random.nextInt(kinds.size()));
		IInventory slots = (IInventory)hive;
		slots.func_70299_a(royal, settler(random, world, kind + 1));
		int count = 1 + random.nextInt(4);
		for (int i = 0; i < count; i++) {
			int other = random.nextInt(3) != 0 ? kind : random.nextBoolean() ? 30 + 100 * random.nextInt(10) : kinds.get(random.nextInt(kinds.size()));
			ItemStack settler = settler(random, world, other + (random.nextInt(8) == 0 ? 1 : 0));
			settler.field_77994_a = 1 + random.nextInt(5);
			slots.func_70299_a(i == 0 && random.nextBoolean() ? drone : others[i], settler);
		}
		String start = changes(new String[slots.func_70302_i_()], slots);

		int first = random.nextInt(2400);
		CS.RNGSUS.setSeed(seed);
		world.tick = 0;
		call(hive, "onTickFirst2", new Class<?>[] {boolean.class}, true);
		String[] before = new String[slots.func_70302_i_()];
		changes(before, slots);
		List<String> log = new ArrayList<>();
		int stings = 0;
		for (int tick = 0; tick < TICKS; tick++) {
			world.tick = tick;
			CS.SERVER_TIME = first + tick;
			call(hive, "onTick2", new Class<?>[] {long.class, boolean.class}, (long)tick, true);
			String changes = changes(before, slots);
			boolean ended = (Boolean)get(hive, "mEndedQueen");
			if (changes.isEmpty() && !ended && stings == world.stings && tick % 1000 != 999) continue;
			stings = world.stings;
			log.add(tick + "|" + get(hive, "mLife") + "|" + get(hive, "mBreedingCountDown") + "|" + ended + "|" + stings + "|" + ((ItemStack[])get(hive, "mOffSpring")).length + "|" + changes);
		}
		return Json.fields().with("sample", "life").with("seed", seed).with("advanced", advanced).with("temperature", WD.envTemp(world, 0, 64, 0))
			.with("rainfall", world.biome.field_76751_G).with("sky", world.sky).with("fed", world.fed).with("time", first).with("ticks", TICKS).with("start", start)
			.with("next", CS.RNGSUS.nextInt()).with("log", log);
	}

	/** Most like it here and do not live long. Some have no genes yet. */
	private static ItemStack settler(Random random, BeeWorld world, int number) {
		ItemStack settler = bee(number);
		if (random.nextInt(10) == 0) return settler;
		BiomeGenBase home = random.nextInt(12) == 0 ? BIOMES[random.nextInt(BIOMES.length)] : world.biome;
		NBTTagCompound genes = genes(home, random.nextInt(12) == 0 ? !world.sky : world.sky, random.nextLong());
		if (random.nextInt(6) != 0) Util.setLifeSpan(genes, 1200 + random.nextInt(4000));
		if (random.nextInt(3) == 0) Util.setNightActive(genes, true);
		if (random.nextInt(3) != 0) Util.setWorkForce(genes, 9000);
		return Util.setBumbleTag(settler, genes);
	}

	/** Every slot that is different now, such as "13=12*1/genes". Remembers how they are. */
	private static String changes(String[] before, IInventory slots) {
		StringBuilder changes = new StringBuilder();
		for (int slot = 0; slot < before.length; slot++) {
			ItemStack stack = slots.func_70301_a(slot);
			String now = stack == null ? "-" : describe(stack);
			if (now.equals(before[slot]) || before[slot] == null && stack == null) {
				before[slot] = now;
				continue;
			}
			before[slot] = now;
			changes.append(changes.length() == 0 ? "" : ";").append(slot).append('=').append(now);
		}
		return changes.toString();
	}

	private static String describe(ItemStack stack) {
		String text = (stack.func_77973_b() instanceof IItemBumbleBee ? "" : "c") + ST.meta_(stack) + "*" + stack.field_77994_a;
		return stack.field_77990_d != null && stack.field_77990_d.func_74764_b("gt.bumble") ? text + "/" + text(stack.field_77990_d.func_74775_l("gt.bumble")) : text;
	}

	/** Humidity, temperature, offspring, aggressiveness, work force and life, and then what is 0 or 1: rain, storm, day, night, outside, inside. */
	private static String text(NBTTagCompound genes) {
		return Util.getHumidityMin(genes) + " " + Util.getHumidityMax(genes) + " " + Util.getTemperatureMin(genes) + " " + Util.getTemperatureMax(genes) + " "
			+ Util.getOffspring(genes) + " " + Util.getAggressiveness(genes) + " " + Util.getWorkForce(genes) + " " + Util.getLifeSpan(genes) + " "
			+ bit(Util.getRainproof(genes)) + bit(Util.getStormproof(genes)) + bit(Util.getDayActive(genes)) + bit(Util.getNightActive(genes))
			+ bit(Util.getOutsideActive(genes)) + bit(Util.getInsideActive(genes));
	}

	private static char bit(boolean value) {
		return value ? '1' : '0';
	}

	// The class of a bumbliary cannot be named here, because it mentions interfaces of other mods.

	private static Object get(TileEntity hive, String name) {
		try {
			return hive.getClass().getField(name).get(hive);
		} catch (ReflectiveOperationException error) {
			throw new IllegalStateException("Cannot read " + name, error);
		}
	}

	private static void call(TileEntity hive, String name, Class<?>[] types, Object... values) {
		try {
			hive.getClass().getMethod(name, types).invoke(hive, values);
		} catch (ReflectiveOperationException error) {
			throw new IllegalStateException("Cannot call " + name, error);
		}
	}

	private static BeeWorld emptyWorld() {
		try {
			Field unsafe = Unsafe.class.getDeclaredField("theUnsafe");
			unsafe.setAccessible(true);
			Unsafe creator = (Unsafe)unsafe.get(null);
			BeeWorld world = (BeeWorld)creator.allocateInstance(BeeWorld.class);
			WorldProvider provider = (WorldProvider)creator.allocateInstance(WorldProviderSurface.class);
			Field field = World.class.getDeclaredField("field_73011_w");
			field.setAccessible(true);
			field.set(world, provider);
			return world;
		} catch (ReflectiveOperationException error) {
			throw new IllegalStateException("Cannot create a world", error);
		}
	}
}
