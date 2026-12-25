package gregtech.worldgen;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;

import java.util.List;
import java.util.Random;

/** Puts a large vein around every third chunk in both directions, and fills in what reaches into a chunk. */
final class VeinGrid {
    private static final int SPACING = 3;
    /** Position in each group of three chunks. */
    private static final int OFFSET = 1;
    /** How many chunks away a vein can begin. The largest ones are 32 blocks wider than their chunk on each side. */
    private static final int REACH = 2;

    private final List<Vein> veins;
    private final int totalWeight;

    VeinGrid(List<Vein> veins) {
        this.veins = veins;
        totalWeight = veins.stream().mapToInt(Vein::weight).sum();
    }

    static boolean isOrigin(int chunkX, int chunkZ) {
        return Math.floorMod(chunkX, SPACING) == OFFSET && Math.floorMod(chunkZ, SPACING) == OFFSET;
    }

    void generate(ChunkBlocks blocks, long seed, int dimension, Random random) {
        if (veins.isEmpty()) return;
        int chunkX = blocks.minX() >> 4;
        int chunkZ = blocks.minZ() >> 4;
        for (int x = chunkX - REACH; x <= chunkX + REACH; x++) {
            for (int z = chunkZ - REACH; z <= chunkZ + REACH; z++) {
                if (!isOrigin(x, z)) continue;
                Vein vein = choose(ChunkRandom.create(seed, dimension, x, z));
                vein.generate(blocks, x << 4, z << 4, ChunkRandom.create(seed, dimension, x, z), random);
            }
        }
    }

    /** Rocks that show where a vein is, for every vein that is near enough. */
    void generateRocks(WorldGenLevel level, ChunkPos chunk, long seed, int dimension, Random random) {
        if (veins.isEmpty()) return;
        for (int x = chunk.x - REACH; x <= chunk.x + REACH; x++) {
            for (int z = chunk.z - REACH; z <= chunk.z + REACH; z++) {
                if (!isOrigin(x, z)) continue;
                Vein vein = choose(ChunkRandom.create(seed, dimension, x, z));
                VeinRocks.generate(level, chunk, vein.data(), ChunkRandom.create(seed, dimension, x, z), random);
            }
        }
    }

    Vein choose(Random random) {
        int remaining = random.nextInt(totalWeight);
        for (Vein vein : veins) {
            remaining -= vein.weight();
            // "Below zero" would be fair. The original gives the first vein slightly more than its share.
            if (remaining <= 0) return vein;
        }
        throw new IllegalStateException("The weights of the veins do not add up");
    }
}
