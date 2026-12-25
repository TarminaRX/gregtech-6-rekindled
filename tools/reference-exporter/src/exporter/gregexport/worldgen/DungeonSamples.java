package gregexport.worldgen;

import gregapi.block.IBlockPlacable;
import gregapi.block.IPrefixBlock;
import gregapi.block.metatype.BlockMetaType;
import gregapi.block.multitileentity.MultiTileEntityBlockInternal;
import gregapi.block.multitileentity.MultiTileEntityRegistry;
import gregapi.code.ItemStackContainer;
import gregapi.data.CS;
import gregapi.data.CS.BlocksGT;
import gregapi.data.IL;
import gregapi.oredict.OreDictMaterial;
import gregapi.worldgen.dungeon.DungeonData;
import gregapi.worldgen.dungeon.IDungeonChunk;
import gregapi.worldgen.dungeon.WorldgenDungeonGT;
import gregexport.Json;
import gregexport.OutputFolder;
import gregexport.data.NbtText;
import gregtech.tileentity.tools.MultiTileEntityMold;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagLong;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.world.World;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

/**
 * Lets the original build whole dungeons in a world in memory, and writes down every block they consist of, so that a port can
 * be compared with them block by block.
 *
 * <p>The original takes some random numbers from a generator that no seed controls. Here it is given a new seed before each
 * room, made from the seed of the dungeon and the place of the room, so that a port can draw the same numbers. Keys get their
 * numbers from the clock; they are written as their place in the row of five keys.
 */
public final class DungeonSamples {
	private DungeonSamples() {}

	/** Chunk coordinates that the original accepts: on its grid of 11 chunks, and far enough from the origin. */
	private static final int[][] CHUNKS = {{27, 5}, {-16, 38}, {5, -27}, {-49, -60}};
	private static final int MOST_DUNGEONS = 16;
	private static final int TIMES_EACH = 2;
	private static final String[] KINDS = {"DungeonChunkRoomWorkshop", "DungeonChunkRoomMiningBedrock", "DungeonChunkRoomLibraryNormal",
		"DungeonChunkRoomFarmMobs", "DungeonChunkRoomFarmCrop", "DungeonChunkRoomFarmFish", "DungeonChunkRoomStorage",
		"DungeonChunkRoomPortalNether", "DungeonChunkRoomPortalEnd", "DungeonChunkRoomEmpty", "DungeonChunkCorridor3"};

	private static DungeonWorld world;
	private static Current current;

	/** What the wrappers find out about the dungeon that is being built. */
	private static final class Current {
		long seed;
		DungeonData data;
		final Map<String, String> rooms = new TreeMap<>();
	}

	public static void export(OutputFolder output) throws IOException {
		Json.Fields environment = environment();
		MultiTileEntityRegistry registry = MultiTileEntityRegistry.getRegistry("gt.multitileentity");
		Block machineBlock = registry.mBlock;
		Instances.setField(MultiTileEntityRegistry.class, registry, "mBlock", machineRecorder(machineBlock));
		recordOres();
		wrapChunks();

		WorldgenDungeonGT generator = null;
		for (Object candidate : CS.GEN_OVERWORLD) if (candidate instanceof WorldgenDungeonGT) generator = (WorldgenDungeonGT)candidate;
		if (generator == null) throw new IllegalStateException("No dungeons in the overworld");

		Map<String, Integer> seen = new TreeMap<>();
		List<Json.Fields> dungeons = new ArrayList<>();
		for (long seed = 1; dungeons.size() < MOST_DUNGEONS && !allSeen(seen); seed++) {
			if (new Random(seed).nextInt(generator.mProbability) != 0) continue;
			int[] chunk = CHUNKS[(int)(seed % CHUNKS.length)];
			world = DungeonWorld.create();
			current = new Current();
			current.seed = seed;
			CS.RNGSUS.setSeed(seed);
			int minX = chunk[0] << 4, minZ = chunk[1] << 4;
			if (!generator.generate(world, null, 0, minX, minZ, minX + 15, minZ + 15, new Random(seed), null, null))
				throw new IllegalStateException("The original refused a dungeon at " + chunk[0] + " " + chunk[1]);
			boolean isNew = dungeons.size() < 4;
			for (String kind : current.rooms.values()) if (seen.containsKey(kind) || contains(KINDS, kind)) {
				if (seen.getOrDefault(kind, 0) < TIMES_EACH) isNew = true;
			}
			if (!isNew) continue;
			for (String kind : current.rooms.values()) seen.merge(kind, 1, Integer::sum);
			dungeons.add(describe(chunk));
		}
		if (!allSeen(seen)) throw new IllegalStateException("Some rooms never came up: " + seen);
		output.writeObjectWithArray("dungeon-samples.json.gz", environment, "dungeons", dungeons);
	}

	private static boolean contains(String[] all, String one) {
		for (String each : all) if (each.equals(one)) return true;
		return false;
	}

	private static boolean allSeen(Map<String, Integer> seen) {
		for (String kind : KINDS) if (seen.getOrDefault(kind, 0) < TIMES_EACH) return false;
		return true;
	}

	/** The seed that the generator without a seed gets before a room, also in a port. */
	static long chanceSeed(long seed, int roomX, int roomZ) {
		return seed ^ (roomX * 341873128712L + roomZ * 132897987541L);
	}

	// What the original finds in its own world

	private static Json.Fields environment() {
		List<Json.Fields> stones = new ArrayList<>();
		for (Block stone : BlocksGT.stones) {
			List<String> slabs = new ArrayList<>();
			for (Block slab : ((BlockMetaType)stone).mSlabs) slabs.add(name(slab));
			stones.add(Json.fields().with("name", name(stone)).with("slabs", slabs));
		}
		List<String> keys = new ArrayList<>();
		for (IL key : IL.KEYS) keys.add(describe(key.get(1)));
		List<Integer> molds = new ArrayList<>(MultiTileEntityMold.MOLD_RECIPES.keySet());
		List<Integer> dyes = new ArrayList<>();
		for (int dye : CS.DYES_INT) dyes.add(dye);
		return Json.fields()
			.with("stones", stones)
			.with("keys", keys)
			.with("moldShapes", molds)
			.with("dyes", dyes)
			.with("hexoriumMonoliths", CS.HEXORIUM_MONOLITHS.length)
			.with("flowers", tiles(BlocksGT.FLOWER_TILES, BlocksGT.FLOWER_METAS))
			.with("potFlowers", tiles(BlocksGT.POT_FLOWER_TILES, BlocksGT.POT_FLOWER_METAS))
			.with("flowersA", block((Block)BlocksGT.FlowersA))
			.with("flowersB", block((Block)BlocksGT.FlowersB))
			.with("saplingsAB", block(BlocksGT.Saplings_AB))
			.with("saplingsCD", block(BlocksGT.Saplings_CD))
			.with("beetroot", BlocksGT.EtFu_Beetroot_Crop == null ? null : name(BlocksGT.EtFu_Beetroot_Crop))
			.with("planks2Slab", name(((BlockMetaType)BlocksGT.Planks2).mSlabs[1]))
			.with("items", items())
			.with("blocks", Json.fields()
				.with("concrete", name(BlocksGT.Concrete)).with("glass", name(BlocksGT.Glass)).with("glowGlass", name(BlocksGT.GlowGlass))
				.with("barsBrass", name(BlocksGT.Bars_Brass)).with("barsSteel", name(BlocksGT.Bars_Steel)).with("spikesSteel", name(BlocksGT.Spikes_Steel))
				.with("glowtus", name(BlocksGT.Glowtus)).with("blockRaw", name((Block)BlocksGT.blockRaw)));
	}

	/** What the original's names of items and fluids stand for, where its rooms use them. */
	private static Json.Fields items() {
		Json.Fields items = Json.fields();
		for (String name : new String[] {"Bottle_Empty", "Bottle_Mercury", "Bottle_Glue", "Bottle_Lubricant", "Bottle_Ink", "Bottle_Purple_Drink",
			"Bottle_Holy_Water", "Bottle_Indigo", "Duct_Tape", "Tool_Lighter_Invar_Full", "Tool_Lighter_Invar_Empty", "Tool_MatchBox_Full"}) {
			ItemStack stack = IL.valueOf(name).get(1);
			items.with("IL." + name, stack == null ? null : describe(stack) + " " + (stack.func_77978_p() == null ? "{}" : NbtText.write(stack.func_77978_p())));
		}
		for (String name : new String[] {"Manual_Elements", "Manual_Alloys", "Manual_Smeltery", "Manual_Random", "Manual_Extenders", "Manual_Steam",
			"Manual_Tools", "Manual_Printer", "Manual_Hunting_Blaze"}) items.with("book." + name, describe(gregapi.util.ST.book(name)));
		for (String name : new String[] {"Purple_Drink", "Vodka", "Mead", "Whiskey_GlenMcKenner", "Wine_Grape_Purple"}) {
			ItemStack filled = gregapi.data.FL.fill(gregapi.data.FL.valueOf(name).make(16000), IL.Bottle_Empty.get(1), false, false);
			items.with("fill." + name, filled == null ? null : describe(filled));
		}
		items.with("lube", gregapi.data.FL.lube(1).getFluid().getName());
		items.with("hammer", describe(gregapi.data.CS.ToolsGT.sMetaTool.getToolWithStats(gregapi.data.CS.ToolsGT.HARDHAMMER, gregapi.data.MT.VanadiumSteel, gregapi.data.MT.WOODS.Spruce)));
		return items;
	}

	private static List<String> tiles(Block[] blocks, byte[] metas) {
		List<String> tiles = new ArrayList<>();
		for (int i = 0; i < blocks.length; i++) tiles.add(name(blocks[i]) + ":" + metas[i]);
		return tiles;
	}

	private static Json.Fields block(Block block) {
		if (block == null) return null;
		return Json.fields().with("name", name(block)).with("maxMeta", ((gregapi.block.IBlockBase)block).maxMeta());
	}

	static String name(Block block) {
		return block == null ? null : Block.field_149771_c.func_148750_c(block);
	}

	private static String describe(ItemStack stack) {
		return Item.field_150901_e.func_148750_c(stack.func_77973_b()) + "/" + stack.func_77960_j();
	}

	// Standing in for blocks that need a real world

	/** Remembers what the machines were placed with instead of making them. */
	private static MultiTileEntityBlockInternal machineRecorder(final Block machineBlock) {
		return Instances.withoutConstructor(MachineRecorder.class).with(machineBlock);
	}

	public static final class MachineRecorder extends MultiTileEntityBlockInternal {
		private Block shown;

		MachineRecorder with(Block shown) {
			this.shown = shown;
			return this;
		}

		@Override
		public boolean placeBlock(World target, int x, int y, int z, byte side, short id, NBTTagCompound nbt, boolean update, boolean force) {
			((DungeonWorld)target).placeMachine(x, y, z, shown, id, side, nbt);
			return true;
		}
	}

	/** Ores in bedrock come from the port's own generator, so they are only marked. */
	private static void recordOres() {
		for (Map<ItemStackContainer, IBlockPlacable> ores : new Map[] {BlocksGT.stoneToNormalOres, BlocksGT.stoneToSmallOres, BlocksGT.stoneToBrokenOres})
			for (Map.Entry<ItemStackContainer, IBlockPlacable> entry : ores.entrySet()) entry.setValue((IBlockPlacable)oreRecorder(entry.getValue()));
		for (String name : new String[] {"crateGtGem", "crateGtDust", "crateGtIngot", "crateGtPlate", "crateGtPlateGem", "crateGtRaw",
			"crateGt64Gem", "crateGt64Dust", "crateGt64Ingot", "crateGt64Plate", "crateGt64PlateGem", "crateGt64Raw", "blockRaw"}) {
			try {
				Field field = BlocksGT.class.getField(name);
				field.set(null, prefixRecorder((IBlockPlacable)field.get(null)));
			} catch (ReflectiveOperationException error) {
				throw new IllegalStateException(error);
			}
		}
		for (String name : new String[] {"ore", "oreSmall", "oreBedrock", "oreSmallBedrock"}) {
			try {
				Field field = BlocksGT.class.getField(name);
				field.set(null, oreRecorder((IBlockPlacable)field.get(null)));
			} catch (ReflectiveOperationException error) {
				throw new IllegalStateException(error);
			}
		}
	}

	/** Blocks of a material keep it in a block entity, so the material is written down instead. */
	private static Object prefixRecorder(final IBlockPlacable original) {
		final Block block = (Block)original;
		InvocationHandler handler = new InvocationHandler() {
			@Override
			public Object invoke(Object proxy, Method method, Object[] arguments) throws Throwable {
				if (method.getName().equals("placeBlock") && arguments != null && arguments.length == 9 && arguments[0] instanceof DungeonWorld) {
					OreDictMaterial found = OreDictMaterial.MATERIAL_ARRAY[(Short)arguments[5]];
					NBTTagCompound data = new NBTTagCompound();
					data.func_74778_a("material", found == null ? "?" : found.mNameInternal);
					((DungeonWorld)arguments[0]).placeMaterialBlock((Integer)arguments[1], (Integer)arguments[2], (Integer)arguments[3], block, data);
					return true;
				}
				return method.invoke(original, arguments);
			}
		};
		return Proxy.newProxyInstance(DungeonSamples.class.getClassLoader(), allInterfaces(original.getClass()), handler);
	}

	private static Object oreRecorder(final IBlockPlacable original) {
		InvocationHandler handler = new InvocationHandler() {
			@Override
			public Object invoke(Object proxy, Method method, Object[] arguments) throws Throwable {
				if (method.getName().equals("placeBlock") && arguments != null && arguments.length == 9 && arguments[0] instanceof DungeonWorld) {
					short material = (Short)arguments[5];
					OreDictMaterial found = OreDictMaterial.MATERIAL_ARRAY[material];
					((DungeonWorld)arguments[0]).placeOre((Integer)arguments[1], (Integer)arguments[2], (Integer)arguments[3], found == null ? "?" : found.mNameInternal);
					return true;
				}
				return method.invoke(original, arguments);
			}
		};
		return Proxy.newProxyInstance(DungeonSamples.class.getClassLoader(), original.getClass().getInterfaces().length > 0
			? allInterfaces(original.getClass()) : new Class<?>[] {IPrefixBlock.class}, handler);
	}

	private static Class<?>[] allInterfaces(Class<?> type) {
		List<Class<?>> all = new ArrayList<>();
		for (Class<?> current = type; current != null; current = current.getSuperclass())
			for (Class<?> each : current.getInterfaces()) if (!all.contains(each)) all.add(each);
		if (!all.contains(IPrefixBlock.class) && IPrefixBlock.class.isAssignableFrom(type)) all.add(IPrefixBlock.class);
		return all.toArray(new Class<?>[0]);
	}

	/** Names each kind of chunk as it succeeds, and seeds the generator without a seed before it. */
	private static void wrapChunks() {
		for (List<IDungeonChunk> list : new List[] {WorldgenDungeonGT.ROOMS, WorldgenDungeonGT.DEAD_END})
			for (int i = 0; i < list.size(); i++) list.set(i, new Named(list.get(i)));
		WorldgenDungeonGT.ROOM_EMPTY = new Named(WorldgenDungeonGT.ROOM_EMPTY);
		WorldgenDungeonGT.CORRIDOR = new Named(WorldgenDungeonGT.CORRIDOR);
		WorldgenDungeonGT.CORRIDOR3 = new Named(WorldgenDungeonGT.CORRIDOR3);
		WorldgenDungeonGT.CORRIDOR4 = new Named(WorldgenDungeonGT.CORRIDOR4);
		WorldgenDungeonGT.ENTRANCE = new Named(WorldgenDungeonGT.ENTRANCE);
		WorldgenDungeonGT.BARRACKS = new Named(WorldgenDungeonGT.BARRACKS);
	}

	private static final class Named implements IDungeonChunk {
		private final IDungeonChunk inner;

		Named(IDungeonChunk inner) {
			this.inner = inner;
		}

		@Override
		public boolean generate(DungeonData data) {
			current.data = data;
			CS.RNGSUS.setSeed(chanceSeed(current.seed, data.mRoomX, data.mRoomZ));
			boolean result = inner.generate(data);
			if (result) current.rooms.put(data.mRoomX + "," + data.mRoomZ, inner.getClass().getSimpleName());
			return result;
		}
	}

	// Writing it down

	private static Json.Fields describe(int[] chunk) {
		DungeonData data = current.data;
		long keyBase = data.mKeyIDs[0];
		List<String> layout = new ArrayList<>();
		for (byte[] row : data.mRoomLayout) {
			StringBuilder text = new StringBuilder();
			for (byte cell : row) text.append(text.length() == 0 ? "" : " ").append(cell);
			layout.add(text.toString());
		}
		List<String> rooms = new ArrayList<>();
		for (Map.Entry<String, String> room : current.rooms.entrySet()) rooms.add(room.getKey() + " " + room.getValue());

		// Every column from x and z, then runs of blocks from the lowest y of the run up.
		Map<String, Integer> palette = new java.util.LinkedHashMap<>();
		Map<Long, Integer> states = new TreeMap<>();
		for (Map.Entry<Long, DungeonWorld.Placed> entry : world.placed().entrySet()) {
			if (world.ores().containsKey(entry.getKey())) continue;
			String state = stateOf(entry.getKey(), entry.getValue(), keyBase);
			Integer index = palette.get(state);
			if (index == null) palette.put(state, index = palette.size());
			states.put(columnFirst(entry.getKey()), index);
		}
		List<String> columns = new ArrayList<>();
		StringBuilder column = null;
		long lastColumn = Long.MIN_VALUE;
		int lastY = Integer.MIN_VALUE;
		for (Map.Entry<Long, Integer> entry : states.entrySet()) {
			long key = entry.getKey();
			long here = key >> 12;
			int y = (int)(key & 0xFFF);
			if (here != lastColumn) {
				if (column != null) columns.add(column.toString());
				int x = (int)(here >> 24) - (1 << 20), z = (int)(here & 0xFFFFFF) - (1 << 20);
				column = new StringBuilder().append(x).append(' ').append(z).append(' ').append(y).append(':').append(entry.getValue());
			} else if (y == lastY + 1) {
				column.append(',').append(entry.getValue());
			} else {
				column.append(' ').append(y).append(':').append(entry.getValue());
			}
			lastColumn = here;
			lastY = y;
		}
		if (column != null) columns.add(column.toString());
		List<String> ores = new ArrayList<>();
		for (Long key : world.ores().keySet()) ores.add(DungeonWorld.x(key) + " " + DungeonWorld.y(key) + " " + DungeonWorld.z(key));

		return Json.fields()
			.with("seed", current.seed)
			.with("chunkX", chunk[0])
			.with("chunkZ", chunk[1])
			.with("x", data.mX - data.mRoomX * 16)
			.with("y", data.mY)
			.with("z", data.mZ - data.mRoomZ * 16)
			.with("color", (int)data.mColor)
			.with("primary", name(data.mPrimary))
			.with("secondary", name(data.mSecondary))
			.with("keys", keyStacks(data, keyBase))
			.with("layout", layout)
			.with("rooms", rooms)
			.with("palette", new ArrayList<>(palette.keySet()))
			.with("columns", columns)
			.with("ores", ores);
	}

	private static List<String> keyStacks(DungeonData data, long keyBase) {
		List<String> keys = new ArrayList<>();
		for (ItemStack key : data.mKeyStacks) keys.add(describe(key) + " " + NbtText.write(normalize(key.func_77978_p(), keyBase)));
		return keys;
	}

	private static long columnFirst(long key) {
		int x = DungeonWorld.x(key), y = DungeonWorld.y(key), z = DungeonWorld.z(key);
		return ((long)(x + (1 << 20)) << 36) | ((long)(z + (1 << 20)) << 12) | y;
	}

	private static String stateOf(long key, DungeonWorld.Placed placed, long keyBase) {
		if (placed.machine >= 0) return "machine " + placed.machine + " " + placed.side + " " + NbtText.write(normalize(placed.data, keyBase));
		if (placed.data != null) return name(placed.block) + " " + placed.data.func_74779_i("material");
		String state = name(placed.block) + ":" + placed.meta;
		String pot = world.potContent(key);
		return pot == null ? state : state + " " + pot;
	}

	/** Item stacks become text with their name, and the numbers of keys their place among the five. */
	private static NBTBase normalize(NBTBase tag, long keyBase) {
		if (tag instanceof NBTTagCompound) {
			NBTTagCompound compound = (NBTTagCompound)tag;
			if (compound.func_74764_b("id") && compound.func_74732_a() == 10 && compound.func_150297_b("id", 2)) {
				ItemStack stack = ItemStack.func_77949_a(compound);
				String text = "stack " + (stack == null ? "?" + compound.func_74765_d("id") : describe(stack)) + "*" + compound.func_74762_e("Count");
				if (compound.func_74764_b("tag") && compound.func_74775_l("tag").func_74764_b(CS.NBT_KEY))
					text += " key" + (keyBase - compound.func_74775_l("tag").func_74763_f(CS.NBT_KEY));
				return new NBTTagString(text);
			}
			NBTTagCompound result = new NBTTagCompound();
			for (Object name : compound.func_150296_c()) {
				NBTBase value = compound.func_74781_a((String)name);
				if (name.equals(CS.NBT_KEY) && value instanceof NBTTagLong) result.func_74782_a((String)name, new NBTTagString("key" + (keyBase - ((NBTTagLong)value).func_150291_c())));
				else result.func_74782_a((String)name, normalize(value, keyBase));
			}
			return result;
		}
		if (tag instanceof NBTTagList) {
			NBTTagList result = new NBTTagList();
			for (Object element : (List<?>)gregexport.PrivateFields.read(NBTTagList.class, tag, "field_74747_a")) result.func_74742_a(normalize((NBTBase)element, keyBase));
			return result;
		}
		return tag;
	}
}
