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
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/**
 * Tries to grow one tree in some of the chunks, like {@code WorldgenOnSurface} and the {@code WorldgenTree} classes.
 *
 * <p>It has to run exactly once per chunk. A single column of the right biome is enough for the whole chunk, so the tree
 * can also stand just outside of the forest.
 */
public final class TreesOnSurfaceFeature extends Feature<TreesOnSurfaceFeature.Configuration> {
    /** Grass and dirt, which is all that {@code BlocksGT.plantableTrees} has without other mods. */
    public static final TagKey<Block> GROUND = TagKey.create(Registries.BLOCK, GregTech.id("trees_generate_on"));

    /**
     * @param avoided         biomes that must not be in the same chunk
     * @param rarity          one in so many chunks gets a try
     * @param rarityElsewhere one in so many chunks without the right biome counts as well, or 0 for none
     */
    public record Configuration(Holder<ConfiguredFeature<?, ?>> tree, HolderSet<Biome> biomes, HolderSet<Biome> avoided,
                                int rarity, int rarityElsewhere) implements FeatureConfiguration {
        static final Codec<Configuration> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ConfiguredFeature.CODEC.fieldOf("tree").forGetter(Configuration::tree),
                RegistryCodecs.homogeneousList(Registries.BIOME).optionalFieldOf("biomes", HolderSet.empty()).forGetter(Configuration::biomes),
                RegistryCodecs.homogeneousList(Registries.BIOME).optionalFieldOf("avoided_biomes", HolderSet.empty()).forGetter(Configuration::avoided),
                ExtraCodecs.POSITIVE_INT.fieldOf("rarity").forGetter(Configuration::rarity),
                ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("rarity_elsewhere", 0).forGetter(Configuration::rarityElsewhere))
                .apply(instance, Configuration::new));

        public Configuration(Holder<ConfiguredFeature<?, ?>> tree, HolderSet<Biome> biomes, int rarity) {
            this(tree, biomes, HolderSet.empty(), rarity, 0);
        }
    }

    public TreesOnSurfaceFeature() {
        super(Configuration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<Configuration> context) {
        WorldGenLevel level = context.level();
        Configuration config = context.config();
        RandomSource random = context.random();
        if (!SurfaceSearch.hasBiome(level, context.origin(), config.biomes())
                && (config.rarityElsewhere() == 0 || random.nextInt(config.rarityElsewhere()) != 0)) return false;
        if (SurfaceSearch.hasBiome(level, context.origin(), config.avoided())) return false;
        BlockPos column = context.origin().offset(random.nextInt(16), 0, random.nextInt(16));
        if (random.nextInt(config.rarity()) != 0) return false;
        return SurfaceSearch.findGround(level, column)
                .filter(ground -> level.getBlockState(ground).is(GROUND) && GrowingSpace.isReplaceable(level, ground.above()))
                .filter(ground -> config.tree().value().place(level, context.chunkGenerator(), random, ground.above()))
                .isPresent();
    }
}
