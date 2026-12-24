package gregexport.worldgen;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A world of a single chunk in memory, just real enough for world generators. No server or save file is behind it. */
final class SampleWorld extends World {
	private SampleChunk chunk;
	private long seed;
	private List<String> placed;

	private SampleWorld() {
		super(null, null, (net.minecraft.world.WorldSettings)null, null, null);
	}

	static SampleWorld create(long seed, int dimension, SampleChunk chunk) {
		WorldProvider provider = Instances.withoutConstructor(WorldProviderSurface.class);
		provider.field_76574_g = dimension;
		SampleWorld world = Instances.withoutConstructor(SampleWorld.class);
		Instances.setField(World.class, world, "field_73011_w", provider);
		world.seed = seed;
		world.chunk = chunk;
		world.placed = new ArrayList<>();
		return world;
	}

	/** Remembers an ore, and puts something in its place that no other ore can replace. */
	void place(int x, int y, int z, String description, Block placeholder) {
		placed.add((x & 15) + " " + y + " " + (z & 15) + " " + description);
		chunk.set(x, y, z, placeholder, 0);
	}

	List<String> placed() {
		return placed;
	}

	@Override
	public long func_72905_C() {
		return seed;
	}

	@Override
	public Block func_147439_a(int x, int y, int z) {
		return chunk.block(x, y, z);
	}

	@Override
	public int func_72805_g(int x, int y, int z) {
		return chunk.meta(x, y, z);
	}

	@Override
	public boolean func_147465_d(int x, int y, int z, Block block, int meta, int flags) {
		chunk.set(x, y, z, block, meta);
		return true;
	}

	@Override
	public Chunk func_72938_d(int x, int z) {
		return chunk;
	}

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
