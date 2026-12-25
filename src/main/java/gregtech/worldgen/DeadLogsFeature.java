package gregtech.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import gregtech.GregTech;
import gregtech.block.tree.DeadWood;
import gregtech.block.tree.TreeBeamBlock;
import gregtech.registry.GTWoods;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/**
 * Leaves a dead log in some of the chunks, either upright or on its side. Like {@code WorldgenLogDry} and its three
 * brothers.
 */
public final class DeadLogsFeature extends Feature<DeadLogsFeature.Configuration> {
    /** Grass, dirt and farmland. The search never gets as far as farmland, though. */
    public static final TagKey<Block> GROUND = TagKey.create(Registries.BLOCK, GregTech.id("dead_logs_generate_on"));

    /** @param rarity one in so many chunks gets a try, if any of these biomes is in it */
    public record Configuration(DeadWood wood, HolderSet<Biome> biomes, int rarity) implements FeatureConfiguration {
        static final Codec<Configuration> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                DeadWood.CODEC.fieldOf("wood").forGetter(Configuration::wood),
                RegistryCodecs.homogeneousList(Registries.BIOME).fieldOf("biomes").forGetter(Configuration::biomes),
                ExtraCodecs.POSITIVE_INT.fieldOf("rarity").forGetter(Configuration::rarity)).apply(instance, Configuration::new));
    }

    public DeadLogsFeature() {
        super(Configuration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<Configuration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        if (!SurfaceSearch.hasBiome(level, context.origin(), context.config().biomes())) return false;
        BlockPos column = context.origin().offset(random.nextInt(16), 0, random.nextInt(16));
        if (random.nextInt(context.config().rarity()) != 0) return false;
        return SurfaceSearch.findGround(level, column).filter(ground -> placeOn(level, ground, context.config().wood(), random)).isPresent();
    }

    /** Also used by tests, which know what the original does with the same random numbers. */
    static boolean placeOn(WorldGenLevel level, BlockPos ground, DeadWood wood, RandomSource random) {
        BlockPos base = ground;
        if (wood == DeadWood.ROTTEN && level.getFluidState(ground).is(FluidTags.WATER)) base = ground.below();
        else if (!accepts(level, ground, wood)) return false;

        BlockState log = GTWoods.deadLogs().stream().filter(dead -> dead.wood() == wood && !dead.isFireproof()).findFirst().orElseThrow()
                .block().get().defaultBlockState();
        switch (random.nextInt(3)) {
            case 0 -> stand(level, base, log, wood, random);
            case 1 -> lie(level, base.above(), log, Direction.Axis.X, wood, random);
            default -> lie(level, base.above(), log, Direction.Axis.Z, wood, random);
        }
        return true;
    }

    private static boolean accepts(WorldGenLevel level, BlockPos ground, DeadWood wood) {
        BlockState soil = level.getBlockState(ground);
        BlockState above = level.getBlockState(ground.above());
        // Mossy logs do not stand on farmland.
        if (wood == DeadWood.MOSSY && soil.is(Blocks.FARMLAND)) return false;
        return switch (wood) {
            case DEAD, MOSSY -> (soil.is(GROUND) || soil.is(BlockTags.SAND)) && above.isAir();
            case ROTTEN -> soil.is(GROUND) && above.isAir();
            case FROZEN -> (soil.is(GROUND) || soil.is(Blocks.SNOW_BLOCK)) && above.is(Blocks.SNOW);
        };
    }

    /** Three to five blocks, partly in the ground. Those in water reach out of it. */
    private static void stand(WorldGenLevel level, BlockPos base, BlockState log, DeadWood wood, RandomSource random) {
        if (random.nextBoolean()) set(level, base.below(), log);
        for (int y = 0; y <= 2; y++) set(level, base.above(y), log);
        int depth = wood == DeadWood.ROTTEN ? SurfaceSearch.WATER_LEVEL - base.getY() : 0;
        if (depth > 0 || random.nextBoolean()) set(level, base.above(3), log);
        if (depth > 1) set(level, base.above(4), log);
        if (depth > 2 && random.nextBoolean()) set(level, base.above(5), log);
    }

    /** Three to five blocks. Mushrooms like the ones with moss. */
    private static void lie(WorldGenLevel level, BlockPos middle, BlockState log, Direction.Axis axis, DeadWood wood, RandomSource random) {
        BlockState lying = log.setValue(RotatedPillarBlock.AXIS, axis).setValue(TreeBeamBlock.SEAMLESS, false);
        if (random.nextBoolean()) set(level, middle.relative(axis, -2), lying);
        for (int along = -1; along <= 1; along++) set(level, middle.relative(axis, along), lying);
        if (random.nextBoolean()) set(level, middle.relative(axis, 2), lying);
        if (wood != DeadWood.MOSSY) return;
        for (int along = -1; along <= 1; along++) {
            BlockPos above = middle.relative(axis, along).above();
            if (!random.nextBoolean() || !level.getBlockState(above).isAir()) continue;
            set(level, above, (random.nextInt(2) == 0 ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM).defaultBlockState());
        }
    }

    /** Neighbours do not notice, so mushrooms stay where they are in bright light. */
    private static void set(WorldGenLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }
}
