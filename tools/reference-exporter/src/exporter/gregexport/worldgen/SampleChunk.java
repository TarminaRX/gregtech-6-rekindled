package gregexport.worldgen;

import gregapi.data.CS;
import gregapi.util.ST;
import net.minecraft.block.Block;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.WorldChunkManager;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import java.util.ArrayList;
import java.util.List;

/** A chunk that exists only in memory. It is made without calling a constructor, because those want a real world. */
final class SampleChunk extends Chunk {
	/** World generators leave bedrock at the bottom alone, so it starts above. */
	private static final int LOWEST = 1;
	private static final int SECTIONS = 8;
	static final int HEIGHT = 16 * SECTIONS;
	/** Every 32 blocks comes one with something else than the main block. */
	private static final int MIXED_LAYER = 20;

	private BiomeGenBase biome;
	private ExtendedBlockStorage[] sections;

	private SampleChunk() {
		super(null, 0, 0);
	}

	/** @param mixed blocks that take turns in the mixed layers, by x and z */
	static SampleChunk create(BiomeGenBase biome, Block main, Block... mixed) {
		SampleChunk chunk = Instances.withoutConstructor(SampleChunk.class);
		chunk.biome = biome;
		chunk.sections = new ExtendedBlockStorage[16];
		for (int section = 0; section < SECTIONS; section++) chunk.sections[section] = new ExtendedBlockStorage(16 * section, true);
		Instances.setField(Chunk.class, chunk, "field_76652_q", chunk.sections);
		Instances.setField(Chunk.class, chunk, "field_76638_b", new int[256]);
		Block bedrock = vanilla("bedrock");
		for (int y = 0; y < HEIGHT; y++) for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++)
			chunk.set(x, y, z, y == 0 ? bedrock : y % 32 == MIXED_LAYER ? mixed[(x + 3 * z) % mixed.length] : main, 0);
		return chunk;
	}

	static Block vanilla(String name) {
		return Block.func_149684_b("minecraft:" + name);
	}

	Block block(int x, int y, int z) {
		return y < 0 || y >= HEIGHT ? CS.NB : sections[y >> 4].func_150819_a(x & 15, y & 15, z & 15);
	}

	int meta(int x, int y, int z) {
		return y < 0 || y >= HEIGHT ? 0 : sections[y >> 4].func_76665_b(x & 15, y & 15, z & 15);
	}

	void set(int x, int y, int z, Block block, int meta) {
		sections[y >> 4].func_150818_a(x & 15, y & 15, z & 15, block);
		sections[y >> 4].func_76654_b(x & 15, y & 15, z & 15, meta);
	}

	/** Every column from the bottom up, for x = 0 with all z first. "stone 7" stands for seven blocks of stone on top of each other. */
	List<String> columns() {
		List<String> columns = new ArrayList<>();
		for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
			StringBuilder column = new StringBuilder();
			String last = null;
			int count = 0;
			for (int y = LOWEST; y <= HEIGHT; y++) {
				String name = y == HEIGHT ? null : ST.regName(block(x, y, z)) + ":" + meta(x, y, z);
				if (last != null && !last.equals(name)) {
					column.append(column.length() == 0 ? "" : ",").append(last).append(' ').append(count);
					count = 0;
				}
				last = name;
				count++;
			}
			columns.add(column.toString());
		}
		return columns;
	}

	@Override
	public BiomeGenBase func_76591_a(int x, int z, WorldChunkManager manager) {
		return biome;
	}

	@Override
	public Block func_150810_a(int x, int y, int z) {
		return block(x, y, z);
	}

	@Override
	public boolean func_150807_a(int x, int y, int z, Block block, int meta) {
		set(x, y, z, block, meta);
		return true;
	}

	@Override
	public int func_76628_c(int x, int y, int z) {
		return meta(x, y, z);
	}
}
