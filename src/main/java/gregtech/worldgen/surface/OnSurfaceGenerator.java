package gregtech.worldgen.surface;

import gregtech.worldgen.SeededGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Random;
import java.util.Set;

/** Puts something on the ground of random columns, like {@code WorldgenOnSurface}. */
abstract class OnSurfaceGenerator implements SeededGenerator {
    private static final int CHUNK = 16;

    private final String name;
    private final int amount;
    private final int probability;

    /** @param probability only one in so many of the chosen columns really gets something */
    OnSurfaceGenerator(String name, int amount, int probability) {
        this.name = name;
        this.amount = Math.max(1, amount);
        this.probability = Math.max(1, probability);
    }

    @Override
    public final String name() {
        return name;
    }

    final int amount() {
        return amount;
    }

    /** How many columns to choose in a chunk with these biomes, compared with the usual amount. */
    abstract int multiplier(Set<String> biomes);

    /** @param ground the first block from above that is full or liquid */
    abstract void place(WorldGenLevel level, BlockPos ground, BlockState state, Random random);

    @Override
    public final void generate(Site site) {
        int count = amount * multiplier(site.biomes());
        if (count <= 0) return;
        Random random = site.random();
        int lowest = Surface.waterLevel(site.dimension()) - 1;
        int highest = lowest * 2 + 16;
        // Two of them can hit the same column.
        boolean[][] chosen = new boolean[CHUNK][CHUNK];
        for (int i = 0; i < count; i++) chosen[random.nextInt(CHUNK)][random.nextInt(CHUNK)] = true;
        for (int x = 0; x < CHUNK; x++) {
            for (int z = 0; z < CHUNK; z++) {
                if (!chosen[x][z] || random.nextInt(probability) != 0) continue;
                BlockPos ground = Surface.findGround(site.level(), site.dimension(), highest, lowest,
                        site.chunk().getMinBlockX() + x, site.chunk().getMinBlockZ() + z);
                if (ground != null) place(site.level(), ground, site.level().getBlockState(ground), random);
            }
        }
    }
}
