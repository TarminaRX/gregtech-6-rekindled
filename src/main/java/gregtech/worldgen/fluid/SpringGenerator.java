package gregtech.worldgen.fluid;

import gregtech.fluid.world.FiniteFluidBlock;
import gregtech.fluid.world.FluidSpringBlockEntity;
import gregtech.fluid.world.WorldFluidKind;
import gregtech.registry.GTGround;
import gregtech.registry.GTWorldFluids;
import gregtech.worldgen.NewChunk;
import gregtech.worldgen.ground.GroundGenerator;
import gregtech.worldgen.ground.OriginalGenerator;
import gregtech.worldgen.ground.Surroundings;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;
import java.util.Random;

/**
 * Lakes of oil, gas, hot water and lava on the bedrock, with the springs that fill them up again, and withered grass far above.
 *
 * <p>The original counts from the bottom of the world, and so does this. Everything that matters there is where it was: the bedrock is just
 * as rough, and the lava of caves begins just as far above it. A chunk has one spring at most, and none if there is ore in its bedrock.
 */
public final class SpringGenerator implements GroundGenerator {
    public static final String ORIGINAL_CLASS = "gregtech.worldgen.WorldgenFluidSpring";
    private static final int DEPTH = 6;
    /** Springs are only below the inner part of the lake. */
    private static final int FIRST_LAYER_WITH_SPRINGS = 3;
    private static final int SPRING_RARITY = 16;
    private static final int INDICATORS = 6;

    private record Spring(String name, int rarity, String fluid, int interval, BlockState lake, BlockState indicator, boolean springs) {}

    private final List<Spring> springs;

    public SpringGenerator(List<OriginalGenerator> originals) {
        springs = originals.stream().filter(original -> original.className().equals(ORIGINAL_CLASS)).map(SpringGenerator::read).toList();
    }

    private static Spring read(OriginalGenerator original) {
        String[] amountAndFluid = original.springFluid().split(" ");
        String fluid = amountAndFluid[1];
        BlockState lake = WorldFluidKind.find(fluid)
                .map(kind -> ((FiniteFluidBlock) kind.block()).withAmount(original.meta() + 1)).orElseGet(Blocks.LAVA::defaultBlockState);
        int grass = original.indicatorType() == 3 ? 0 : 3 + original.indicatorType();
        BlockState indicator = List.copyOf(GTGround.GRASSES.values()).get(grass).block().get().defaultBlockState();
        return new Spring(original.name(), original.probability(), fluid, Integer.parseInt(amountAndFluid[0]), lake, indicator, !original.noSpring());
    }

    @Override
    public void generate(NewChunk chunk) {
        for (Spring spring : springs) {
            Random random = chunk.random(spring.name);
            if (random.nextInt(spring.rarity) != 0) continue;
            // The second question is about coltan, which has a place of its own.
            if (chunk.hasOreInBedrock() || !hasPlainBedrock(chunk)) return;
            generateLake(chunk, spring, random);
            for (int i = 0; i < INDICATORS; i++) generateIndicator(chunk, spring, random);
            return;
        }
    }

    private static boolean hasPlainBedrock(NewChunk chunk) {
        int bottom = chunk.level().getMinBuildHeight();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                if (!chunk.level().getBlockState(new BlockPos(chunk.minX() + x, bottom, chunk.minZ() + z)).is(Blocks.BEDROCK)) return false;
            }
        }
        return true;
    }

    private static void generateLake(NewChunk chunk, Spring spring, Random random) {
        WorldGenLevel level = chunk.level();
        BlockState lid = (chunk.dimension() == NewChunk.NETHER ? Blocks.NETHERRACK : Blocks.DEEPSLATE).defaultBlockState();
        BlockPos bottom = new BlockPos(chunk.minX(), level.getMinBuildHeight(), chunk.minZ());
        for (int layer = 0; layer <= DEPTH; layer++) {
            for (int x = layer; x < 16 - layer; x++) {
                for (int z = layer; z < 16 - layer; z++) {
                    BlockPos pos = bottom.offset(x, layer, z);
                    BlockState above = level.getBlockState(pos.above());
                    if (!Surroundings.isFull(above) || above.is(BlockTags.LEAVES)) level.setBlock(pos.above(), lid, Block.UPDATE_CLIENTS);
                    if (layer > 0) level.setBlock(pos, spring.lake, Block.UPDATE_CLIENTS);
                    // Without a spring the original draws no number for it.
                    if (spring.springs && layer >= FIRST_LAYER_WITH_SPRINGS && random.nextInt(SPRING_RARITY) == 0) placeSpring(level, bottom.offset(x, 0, z), spring);
                }
            }
        }
    }

    private static void placeSpring(WorldGenLevel level, BlockPos pos, Spring spring) {
        if (!level.getBlockState(pos).is(Blocks.BEDROCK)) return;
        level.setBlock(pos, GTWorldFluids.springs().get(spring.fluid).get().defaultBlockState(), Block.UPDATE_CLIENTS);
        if (level.getBlockEntity(pos) instanceof FluidSpringBlockEntity entity) entity.setInterval(spring.interval);
    }

    /** Colours about half of the grass around a random place. */
    private static void generateIndicator(NewChunk chunk, Spring spring, Random random) {
        WorldGenLevel level = chunk.level();
        int x = chunk.minX() + 4 + random.nextInt(8);
        int z = chunk.minZ() + 4 + random.nextInt(8);
        int lowest = chunk.waterLevel() - 1;
        // Mountains are higher today than anything that the original looks at.
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, Math.max(lowest * 2 + 16, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z)), z);
        for (; pos.getY() > lowest; pos.move(0, -1, 0)) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof LiquidBlock || state.getBlock() instanceof FarmBlock) return;
            if (!Surroundings.isFull(state) || state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES)) continue;
            if (!isGrass(state)) return;
            for (BlockPos near : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) {
                if (random.nextBoolean() && isGrass(level.getBlockState(near))) level.setBlock(near, spring.indicator, Block.UPDATE_CLIENTS);
            }
            return;
        }
    }

    private static boolean isGrass(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK) || GTGround.GRASSES.values().stream().anyMatch(grass -> state.is(grass.block().get()));
    }
}
