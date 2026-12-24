package gregtech.worldgen;

import java.util.Random;

/** Adds something to a single chunk. Several threads may use the same generator, so it must not remember anything. */
interface OreGenerator {
    /**
     * @param noise  decides about the layers of this world and dimension
     * @param random shared by all generators of the chunk, one after the other
     */
    void generate(ChunkBlocks blocks, LayerNoise noise, Random random);
}
