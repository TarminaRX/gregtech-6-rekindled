package gregtech.worldgen;

import net.minecraft.world.level.WorldGenLevel;

/** Lets bushes in the same area bear the same berries, with the noise that also spreads the layers of rock. */
public final class BushKinds {
    private static final int HEIGHT = 300;

    private BushKinds() {}

    /** @return a number below {@code count} */
    public static int choose(WorldGenLevel level, int dimension, int x, int z, int count) {
        return new LayerNoise(level.getSeed(), dimension).choose(x / 2, HEIGHT, z / 2, count);
    }
}
