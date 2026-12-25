package gregexport.worldgen;

import gregapi.data.CS;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityFlowerPot;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A world in memory for the dungeons of the original, with ground that follows a fixed rule, so that a port can build the
 * same ground. It remembers every place that something was put into.
 */
final class DungeonWorld extends World {
	static final int HEIGHT = 256;

	/** What the original put down: a block, or the data that a machine was placed with. */
	static final class Placed {
		final Block block;
		final int meta;
		/** The number of the machine, or -1 for a plain block. */
		final int machine;
		final byte side;
		final NBTTagCompound data;

		Placed(Block block, int meta) {
			this(block, meta, -1, (byte)0, null);
		}

		Placed(Block block, int meta, int machine, byte side, NBTTagCompound data) {
			this.block = block;
			this.meta = meta;
			this.machine = machine;
			this.side = side;
			this.data = data;
		}
	}

	private Map<Long, Placed> placed;
	private Map<Long, TileEntity> tiles;
	private Map<Long, String> ores;
	private Chunk anyChunk;

	private DungeonWorld() {
		super(null, null, (net.minecraft.world.WorldSettings)null, null, null);
	}

	static DungeonWorld create() {
		WorldProvider provider = Instances.withoutConstructor(WorldProviderSurface.class);
		provider.field_76574_g = 0;
		DungeonWorld world = Instances.withoutConstructor(DungeonWorld.class);
		Instances.setField(World.class, world, "field_73011_w", provider);
		world.placed = new LinkedHashMap<>();
		world.tiles = new HashMap<>();
		world.ores = new HashMap<>();
		world.anyChunk = Instances.withoutConstructor(Chunk.class);
		return world;
	}

	static long key(int x, int y, int z) {
		return ((long)(x + (1 << 20)) << 36) | ((long)(z + (1 << 20)) << 12) | y;
	}

	static int x(long key) {return (int)(key >>> 36) - (1 << 20);}
	static int z(long key) {return (int)((key >>> 12) & 0xFFFFFF) - (1 << 20);}
	static int y(long key) {return (int)(key & 0xFFF);}

	/**
	 * The ground before the dungeon. The port builds the same: bedrock at the bottom, stone, three layers of dirt and grass at 63,
	 * a cave right below the floor of every fourth chunk and some water above, so that pillars and glass ceilings are needed.
	 */
	static Block ground(int x, int y, int z) {
		if (y < 0 || y >= HEIGHT) return CS.NB;
		if (y == 0) return Blocks.field_150357_h;
		int chunkX = x >> 4, chunkZ = z >> 4, inX = x & 15, inZ = z & 15;
		if (Math.floorMod(chunkX * 5 + chunkZ * 11, 4) == 0 && y >= 6 && y <= 19 && inX >= 3 && inX <= 12 && inZ >= 3 && inZ <= 12) return CS.NB;
		if (Math.floorMod(chunkX * 7 + chunkZ * 3, 8) == 0 && y >= 24 && y <= 30 && inX >= 2 && inX <= 13 && inZ >= 2 && inZ <= 13) return Blocks.field_150355_j;
		if (y <= 59) return Blocks.field_150348_b;
		if (y <= 62) return Blocks.field_150346_d;
		if (y == 63) return Blocks.field_150349_c;
		return CS.NB;
	}

	void placeMachine(int x, int y, int z, Block block, int id, byte side, NBTTagCompound data) {
		long key = key(x, y, z);
		tiles.remove(key);
		ores.remove(key);
		placed.put(key, new Placed(block, 0, id, side, data == null ? new NBTTagCompound() : (NBTTagCompound)data.func_74737_b()));
	}

	void placeMaterialBlock(int x, int y, int z, Block block, NBTTagCompound data) {
		long key = key(x, y, z);
		tiles.remove(key);
		ores.remove(key);
		placed.put(key, new Placed(block, 0, -1, (byte)0, data));
	}

	void placeOre(int x, int y, int z, String description) {
		ores.put(key(x, y, z), description);
	}

	Map<Long, Placed> placed() {
		return placed;
	}

	Map<Long, String> ores() {
		return ores;
	}

	/** What lies in a flower pot. */
	String potContent(long key) {
		TileEntity tile = tiles.get(key);
		if (!(tile instanceof TileEntityFlowerPot)) return null;
		TileEntityFlowerPot pot = (TileEntityFlowerPot)tile;
		if (pot.func_145965_a() == null) return "";
		return Item.field_150901_e.func_148750_c(pot.func_145965_a()) + ":" + pot.func_145966_b();
	}

	@Override
	public Block func_147439_a(int x, int y, int z) {
		Placed here = placed.get(key(x, y, z));
		return here == null ? ground(x, y, z) : here.block;
	}

	@Override
	public int func_72805_g(int x, int y, int z) {
		Placed here = placed.get(key(x, y, z));
		return here == null ? 0 : here.meta;
	}

	@Override
	public boolean func_147465_d(int x, int y, int z, Block block, int meta, int flags) {
		if (y < 0 || y >= HEIGHT) return false;
		long key = key(x, y, z);
		tiles.remove(key);
		ores.remove(key);
		placed.put(key, new Placed(block, meta));
		if (block == Blocks.field_150457_bL) {
			TileEntityFlowerPot pot = new TileEntityFlowerPot();
			pot.func_145834_a(this);
			tiles.put(key, pot);
		}
		return true;
	}

	@Override
	public boolean func_72921_c(int x, int y, int z, int meta, int flags) {
		Placed here = placed.get(key(x, y, z));
		placed.put(key(x, y, z), new Placed(here == null ? ground(x, y, z) : here.block, meta));
		return true;
	}

	@Override
	public TileEntity func_147438_o(int x, int y, int z) {
		return tiles.get(key(x, y, z));
	}

	@Override
	public void func_147455_a(int x, int y, int z, TileEntity tile) {
		tiles.put(key(x, y, z), tile);
	}

	@Override
	public boolean func_72899_e(int x, int y, int z) {
		return y >= 0 && y < HEIGHT;
	}

	@Override
	public boolean func_147437_c(int x, int y, int z) {
		return func_147439_a(x, y, z) == CS.NB;
	}

	/** The ground of these samples has no open sky below the surface. */
	@Override
	public boolean func_72937_j(int x, int y, int z) {
		for (int above = HEIGHT - 1; above > y; above--) if (func_147439_a(x, above, z) != CS.NB) return false;
		return true;
	}

	@Override
	public int func_72800_K() {
		return HEIGHT;
	}

	@Override
	public Chunk func_72964_e(int x, int z) {
		return anyChunk;
	}

	@Override
	public Chunk func_72938_d(int x, int z) {
		return anyChunk;
	}

	@Override public void func_72915_b(EnumSkyBlock type, int x, int y, int z, int value) {}
	@Override public boolean func_147451_t(int x, int y, int z) {return true;}
	@Override public void func_147471_g(int x, int y, int z) {}
	@Override public void func_147444_c(int x, int y, int z, Block block) {}
	@Override public void func_147453_f(int x, int y, int z, Block block) {}
	@Override public void func_147475_p(int x, int y, int z) {}

	@Override
	@SuppressWarnings("rawtypes")
	public List func_72872_a(Class type, AxisAlignedBB box) {
		return Collections.emptyList();
	}

	@Override
	protected IChunkProvider func_72970_h() {
		return null;
	}

	@Override
	protected int func_152379_p() {
		return 0;
	}

	@Override
	public Entity func_73045_a(int id) {
		return null;
	}
}
