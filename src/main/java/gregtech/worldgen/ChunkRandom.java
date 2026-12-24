package gregtech.worldgen;

import java.util.Random;

/** The original's random numbers for a chunk. They decide which vein is where, so the calculation must not change. */
final class ChunkRandom {
    /** Java's random numbers start out too similar for similar seeds, so the first ones are thrown away. */
    private static final int NUMBERS_TO_SKIP = 50;

    private ChunkRandom() {}

    static Random create(long worldSeed, int dimension, int chunkX, int chunkZ) {
        long seed = worldSeed ^ dimension;
        Random factors = new Random(seed);
        skip(factors);
        // Reads like "(x >> 2) + 1" but means "x >> 3". The original has it this way.
        long factorX = factors.nextLong() >> 2 + 1L;
        long factorZ = factors.nextLong() >> 2 + 1L;
        Random random = new Random(seed ^ factorX * chunkX + factorZ * chunkZ);
        skip(random);
        return random;
    }

    private static void skip(Random random) {
        for (int i = 0; i < NUMBERS_TO_SKIP; i++) random.nextInt(0x00ffffff);
    }
}
