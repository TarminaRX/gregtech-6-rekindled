package gregtech.worldgen.surface;

import gregtech.material.MaterialCatalog;
import gregtech.registry.GTPlacedRocks;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;

import java.util.EnumSet;
import java.util.Random;
import java.util.Set;

/** Ordinary rocks, flint, and sometimes a piece of a meteorite. */
public final class RocksGenerator extends OnSurfaceGenerator {
    public static final String ORIGINAL_CLASS = "gregtech.worldgen.WorldgenRocks";
    private static final Set<OldBiomeGroup> BIOMES = EnumSet.complementOf(EnumSet.of(OldBiomeGroup.JUNGLE, OldBiomeGroup.RIVER));
    private static final int METEORITE_RARITY = 12;
    private static final int RAW_ORE_RARITY = 4;

    public RocksGenerator(String name, int amount, int probability) {
        super(name, amount, probability);
    }

    @Override
    int multiplier(Set<String> biomes) {
        return BIOMES.stream().anyMatch(group -> group.hasAny(biomes)) ? 1 : 0;
    }

    @Override
    void place(WorldGenLevel level, BlockPos ground, BlockState state, Random random) {
        BlockPos pos = ground.above();
        if (!Surface.isSoil(state) && !Surface.isSand(state) || !Surface.isReplaceable(level.getBlockState(pos))) return;
        Surface.clear(level, pos);
        GTPlacedRocks.generateRock(level, pos, random.nextInt(amount()) == 0 ? special(random) : ItemStack.EMPTY);
    }

    private static ItemStack special(Random random) {
        if (random.nextInt(METEORITE_RARITY) != 0) return new ItemStack(Items.FLINT);
        String form = random.nextInt(RAW_ORE_RARITY) == 0 ? "oreRaw" : "rockGt";
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material("MeteoricIron"), 1);
    }
}
