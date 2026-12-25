package gregtech.worldgen;

import gregtech.block.OreKind;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;

/**
 * A chunk that is just being generated, with everything that the original knows about it.
 *
 * <p>Every generator gets random numbers of its own, so that a new one does not change what the others do.
 */
public final class NewChunk {
    /** The original's numbers of the dimensions. */
    public static final int OVERWORLD = 0;
    public static final int NETHER = -1;

    private static final int WATER_LEVEL = 62;
    private static final int LAVA_LEVEL = 31;
    private static final int SIZE = 16;

    private final WorldGenLevel level;
    private final ChunkAccess chunk;
    private final int dimension;
    private final LayerNoise noise;
    private final List<Set<String>> biomesOfColumns;
    private final Set<String> biomes = new HashSet<>();
    private final int differentBiomes;

    public NewChunk(WorldGenLevel level, ChunkAccess chunk, int dimension) {
        this.level = level;
        this.chunk = chunk;
        this.dimension = dimension;
        noise = new LayerNoise(level.getSeed(), dimension);
        List<Set<String>> columns = new ArrayList<>(SIZE * SIZE);
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) columns.add(biomesAtSurface(minX() + x, minZ() + z));
        }
        biomesOfColumns = columns;
        Set<Set<String>> different = new HashSet<>(columns);
        different.forEach(biomes::addAll);
        differentBiomes = different.size();
    }

    private Set<String> biomesAtSurface(int x, int z) {
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        return OldBiomes.namesOf(level.getBiome(new BlockPos(x, y, z)).unwrapKey().orElse(Biomes.PLAINS));
    }

    public WorldGenLevel level() {
        return level;
    }

    public ChunkAccess chunk() {
        return chunk;
    }

    public int dimension() {
        return dimension;
    }

    public int minX() {
        return chunk.getPos().getMinBlockX();
    }

    public int minZ() {
        return chunk.getPos().getMinBlockZ();
    }

    /** The highest block of the sea, or of the lava in the nether. */
    public int waterLevel() {
        return dimension == NETHER ? LAVA_LEVEL : WATER_LEVEL;
    }

    /** Whether any column of the chunk has a biome of a group. */
    public boolean touches(Set<String> group) {
        return OldWaters.areIn(biomes, group);
    }

    /** Whether there are several biomes, so that different kinds of water could meet. */
    public boolean isAtBorder() {
        return differentBiomes > 1;
    }

    /** Whether a column has a biome of a group. Both numbers go from 0 to 15. */
    public boolean isIn(int x, int z, Set<String> group) {
        return OldWaters.areIn(biomesOfColumns.get(x * SIZE + z), group);
    }

    public Random random(String generator) {
        return random(level.getSeed(), generator, dimension, chunk.getPos());
    }

    /** The random numbers that a generator gets in some chunk. */
    public static Random random(long seed, String generator, int dimension, ChunkPos pos) {
        return ChunkRandom.create(seed ^ generator.hashCode(), dimension, pos.x, pos.z);
    }

    /** Whether there is ore in the bedrock below, which leaves no room for a spring. */
    public boolean hasOreInBedrock() {
        return (dimension == NETHER ? OreDimension.NETHER : OreDimension.OVERWORLD).hasOreInBedrock(level.getSeed(), chunk.getPos());
    }

    /** The original's noise, a number from 0 to {@code options - 1}. */
    public int noise(int x, int y, int z, int options) {
        return noise.choose(x, y, z, options);
    }

    /** Finds the block of an ore for a ground. The result is null where it does not exist. */
    public static Function<Block, BlockState> ore(String material, OreKind kind) {
        OreHosts.Ore ore = Hosts.ALL.ore(material, kind);
        return ore::in;
    }

    private static final class Hosts {
        static final OreHosts ALL = new OreHosts();
    }

    /** Swaps many blocks of this chunk quickly. Only for those that are equally solid, see {@link ChunkBlocks}. */
    public void edit(Edit edit) {
        try (ChunkBlocks blocks = new ChunkBlocks(chunk, (x, z) -> biomes)) {
            edit.apply(new Blocks(blocks));
        }
    }

    public interface Edit {
        void apply(Blocks blocks);
    }

    /** Coordinates are those of the world. */
    public static final class Blocks {
        private final ChunkBlocks blocks;

        private Blocks(ChunkBlocks blocks) {
            this.blocks = blocks;
        }

        public BlockState get(int x, int y, int z) {
            return blocks.get(x, y, z);
        }

        public void set(int x, int y, int z, BlockState state) {
            blocks.set(x, y, z, state);
        }
    }
}
