package gregtech.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import gregtech.GregTech;
import gregtech.block.tree.GrowingSpace;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/**
 * Tries to grow one tree in some of the chunks, like {@code WorldgenOnSurface} and {@code WorldgenTreeRubber}.
 *
 * <p>It has to run exactly once per chunk. A single column of the right biome is enough for the whole chunk, so the tree
 * can also stand just outside of the forest.
 */
public final class TreesOnSurfaceFeature extends Feature<TreesOnSurfaceFeature.Configuration> {
    /** Grass and dirt, which is all that {@code BlocksGT.plantableTrees} has without other mods. */
    public static final TagKey<Block> GROUND = TagKey.create(Registries.BLOCK, GregTech.id("trees_generate_on"));

    /** The search for the ground goes from the top to the bottom. Sea level is 62 in the original. */
    private static final int BOTTOM = 62 - 1;
    private static final int TOP = 2 * BOTTOM + 16;

    /** @param rarity one in so many chunks gets a try */
    public record Configuration(Holder<ConfiguredFeature<?, ?>> tree, HolderSet<Biome> biomes, int rarity) implements FeatureConfiguration {
        static final Codec<Configuration> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ConfiguredFeature.CODEC.fieldOf("tree").forGetter(Configuration::tree),
                RegistryCodecs.homogeneousList(Registries.BIOME).fieldOf("biomes").forGetter(Configuration::biomes),
                ExtraCodecs.POSITIVE_INT.fieldOf("rarity").forGetter(Configuration::rarity)).apply(instance, Configuration::new));
    }

    public TreesOnSurfaceFeature() {
        super(Configuration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<Configuration> context) {
        WorldGenLevel level = context.level();
        Configuration config = context.config();
        RandomSource random = context.random();
        if (!hasBiome(level, context.origin(), config.biomes())) return false;
        BlockPos column = context.origin().offset(random.nextInt(16), 0, random.nextInt(16));
        if (random.nextInt(config.rarity()) != 0) return false;

        for (BlockPos pos = column.atY(TOP); pos.getY() >= BOTTOM; pos = pos.below()) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof FarmBlock) return false;
            boolean isInTheWay = !state.getFluidState().isEmpty()
                    || state.isSolidRender(level, pos) && !state.is(BlockTags.LOGS) && !state.is(BlockTags.LEAVES);
            if (!isInTheWay) continue;
            return state.is(GROUND) && GrowingSpace.isReplaceable(level, pos.above())
                    && config.tree().value().place(level, context.chunkGenerator(), random, pos.above());
        }
        return false;
    }

    private static boolean hasBiome(WorldGenLevel level, BlockPos chunk, HolderSet<Biome> biomes) {
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                BlockPos column = chunk.offset(x, 0, z);
                int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, column.getX(), column.getZ());
                if (biomes.contains(level.getBiome(column.atY(surface)))) return true;
            }
        }
        return false;
    }
}
