package gregtech.worldgen;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/**
 * Fills one chunk with rocks and ores. It has to run exactly once per chunk, after everything that looks for stone.
 *
 * <p>All its random numbers come from the world seed and the position, as in the original, and not from the game's own
 * source. It never touches other chunks.
 */
public final class OreFeature extends Feature<OreFeature.Configuration> {
    public record Configuration(OreDimension dimension) implements FeatureConfiguration {
        static final Codec<Configuration> CODEC = StringRepresentable.fromEnum(OreDimension::values)
                .fieldOf("dimension").xmap(Configuration::new, Configuration::dimension).codec();
    }

    public OreFeature() {
        super(Configuration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<Configuration> context) {
        WorldGenLevel level = context.level();
        ChunkAccess chunk = level.getChunk(context.origin());
        context.config().dimension().generator()
                .generate(level, chunk, (x, z) -> OldBiomes.namesOf(surfaceBiome(level, x, z)), level.getSeed());
        return true;
    }

    private static ResourceKey<Biome> surfaceBiome(WorldGenLevel level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        return level.getBiome(new BlockPos(x, y, z)).unwrapKey().orElse(Biomes.PLAINS);
    }
}
