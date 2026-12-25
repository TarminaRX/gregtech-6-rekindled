package gregtech.worldgen.surface;

import gregtech.registry.GTPlacedRocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Random;
import java.util.Set;

/** Sticks, most of them in woods and swamps. */
public final class SticksGenerator extends OnSurfaceGenerator {
    public static final String ORIGINAL_CLASS = "gregtech.worldgen.WorldgenSticks";

    public SticksGenerator(String name, int amount, int probability) {
        super(name, amount, probability);
    }

    @Override
    int multiplier(Set<String> biomes) {
        if (OldBiomeGroup.WOODS.hasAny(biomes) || OldBiomeGroup.SWAMP.hasAny(biomes)) return 3;
        if (OldBiomeGroup.RIVER.hasAny(biomes) || OldBiomeGroup.PLAINS.hasAny(biomes) || OldBiomeGroup.SAVANNA.hasAny(biomes)
                || biomes.contains("wasteland forest")) return 2;
        return OldBiomeGroup.TAIGA.hasAny(biomes) || OldBiomeGroup.MESA.hasAny(biomes) || OldBiomeGroup.WASTELANDS.hasAny(biomes) ? 1 : 0;
    }

    @Override
    void place(WorldGenLevel level, BlockPos ground, BlockState state, Random random) {
        BlockPos pos = ground.above();
        if (!Surface.isSoil(state) || !Surface.isReplaceable(level.getBlockState(pos))) return;
        Surface.clear(level, pos);
        level.setBlock(pos, GTPlacedRocks.STICK.get().defaultBlockState(), Block.UPDATE_CLIENTS);
    }
}
