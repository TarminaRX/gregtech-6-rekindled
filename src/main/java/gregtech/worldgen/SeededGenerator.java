package gregtech.worldgen;

import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;

import java.util.Random;
import java.util.Set;

/**
 * Adds something to a finished chunk, with random numbers of its own.
 *
 * <p>These run after all {@link OreGenerator}s, and unlike those they see the whole level. They may write to the eight
 * chunks around theirs as well. Several threads may use the same one, so it must not remember anything.
 */
public interface SeededGenerator {
    /** Has to be different for each, because it decides about the random numbers. */
    String name();

    void generate(Site site);

    /**
     * Where to generate.
     *
     * @param dimension number of the dimension in the original
     * @param random    follows from the seed of the world, the chunk and the name of the generator
     * @param biomes    the names that the biomes in this chunk had in the original
     */
    record Site(WorldGenLevel level, ChunkPos chunk, int dimension, Random random, Set<String> biomes) {}
}
