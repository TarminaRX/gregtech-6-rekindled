package gregtech.worldgen.surface;

import gregtech.registry.GTPlants;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Random;
import java.util.Set;

/** Glowtus in all colours on the water of jungles. */
public final class GlowtusGenerator extends OnSurfaceGenerator {
    public static final String ORIGINAL_CLASS = "gregtech.worldgen.WorldgenGlowtus";

    public GlowtusGenerator(String name, int amount, int probability) {
        super(name, amount, probability);
    }

    @Override
    int multiplier(Set<String> biomes) {
        return OldBiomeGroup.JUNGLE.hasAny(biomes) || biomes.contains("fire swamp") ? 1 : 0;
    }

    @Override
    void place(WorldGenLevel level, BlockPos ground, BlockState state, Random random) {
        BlockPos pos = ground.above();
        if (!level.getBlockState(pos).isAir()) return;
        BlockState glowtus = GTPlants.glowtus().get(random.nextInt(GTPlants.glowtus().size())).get().defaultBlockState();
        if (glowtus.canSurvive(level, pos)) level.setBlock(pos, glowtus, Block.UPDATE_CLIENTS);
    }
}
