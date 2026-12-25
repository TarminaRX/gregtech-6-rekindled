package gregtech.bee;

import gregtech.block.RockShape;
import gregtech.block.plant.IndicatorFlowerBlock;
import gregtech.block.tree.TreeTypes;
import gregtech.fluid.world.WorldFluid;
import gregtech.registry.GTGround;
import gregtech.registry.GTPlants;
import gregtech.registry.GTRocks;
import gregtech.registry.GTTrees;
import gregtech.worldgen.OldBiomes;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.EnumSet;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

/** Looks around a hive for what its bees need. Those that visit flowers also spread them. */
public final class FlowerSearch {
    private static final Set<Block> STONES = Set.of(Blocks.STONE, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.MOSSY_STONE_BRICKS, Blocks.OBSIDIAN,
            Blocks.NETHERRACK, Blocks.END_STONE, Blocks.SANDSTONE, Blocks.GRAVEL, Blocks.SAND, Blocks.RED_SAND, Blocks.MUD, Blocks.COBBLED_DEEPSLATE);
    private static final Set<Block> SNOW = Set.of(Blocks.ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.SNOW, Blocks.SNOW_BLOCK, Blocks.POWDER_SNOW);
    private static final Set<Block> MUSHROOMS = Set.of(Blocks.MYCELIUM, Blocks.RED_MUSHROOM, Blocks.BROWN_MUSHROOM, Blocks.RED_MUSHROOM_BLOCK,
            Blocks.BROWN_MUSHROOM_BLOCK, Blocks.MUSHROOM_STEM);
    private static final Set<String> MAGICAL_BIOMES = Set.of("magical forest", "eldritch", "enchanted forest", "mystic grove", "alfheim", "tainted land",
            "eerie", "wyvernbiome", "ominous woods");

    private FlowerSearch() {}

    /** Needs the blocks of this mod, so it waits until somebody looks. */
    private static final class Own {
        static final Set<Block> ROCKS = GTRocks.rocks().values().stream().flatMap(shapes ->
                EnumSet.of(RockShape.STONE, RockShape.COBBLESTONE, RockShape.MOSSY_COBBLESTONE, RockShape.MOSSY_BRICKS).stream().map(shape -> (Block) shapes.get(shape).get()))
                .collect(Collectors.toUnmodifiableSet());
        static final Set<Block> CLAYS = GTGround.all().stream().filter(ground -> ground.kind() == GTGround.Kind.CLAY)
                .map(ground -> (Block) ground.block().get()).collect(Collectors.toUnmodifiableSet());
        static final Block RAINBOW_LEAVES = GTTrees.get(TreeTypes.RAINBOWOOD).leaves().get();
    }

    /**
     * Whether there is something for a family, up to so many blocks away in each direction.
     *
     * @param random also decides where to look first, which matters for flowers that spread
     */
    public static boolean finds(Level level, BlockPos hive, BeeFamily family, int range, Random random) {
        int[] x = order(range, random.nextBoolean());
        int[] y = order(range, random.nextBoolean());
        int[] z = order(range, random.nextBoolean());
        boolean likesFlowers = family.likes() == BeeFamily.Likes.FLOWERS;
        boolean xFirst = !likesFlowers || random.nextBoolean();
        if (family.likes() == BeeFamily.Likes.MAGIC && isMagical(level, hive)) return true;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int up : y) {
            for (int first : xFirst ? x : z) {
                for (int second : xFirst ? z : x) {
                    pos.setWithOffset(hive, xFirst ? first : second, up, xFirst ? second : first);
                    if (!level.isLoaded(pos)) continue;
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir()) continue;
                    if (likesFlowers ? visit(level, pos.immutable(), state, random) : suits(state, family.likes())) return true;
                }
            }
        }
        return false;
    }

    /** 0, 1, -1, 2, -2 and so on, or the other way round. */
    private static int[] order(int range, boolean upwards) {
        int[] order = new int[2 * range + 1];
        for (int i = 1; i <= range; i++) {
            order[2 * i - 1] = upwards ? i : -i;
            order[2 * i] = upwards ? -i : i;
        }
        return order;
    }

    private static boolean isMagical(Level level, BlockPos pos) {
        return level.getBiome(pos).unwrapKey().stream().flatMap(biome -> OldBiomes.namesOf(biome).stream()).anyMatch(MAGICAL_BIOMES::contains);
    }

    private static boolean suits(BlockState state, BeeFamily.Likes likes) {
        Block block = state.getBlock();
        return switch (likes) {
            case FLOWERS -> false; // They are visited one by one.
            case WATER -> isWater(state);
            case MAGIC -> block == Own.RAINBOW_LEAVES;
            case NETHER_WART -> block == Blocks.NETHER_WART || block == Blocks.WITHER_ROSE;
            case CHORUS -> block == Blocks.CHORUS_FLOWER || block == Blocks.DRAGON_EGG;
            case STONE -> STONES.contains(block) || state.is(BlockTags.BASE_STONE_OVERWORLD) || Own.ROCKS.contains(block);
            case COCOA -> block == Blocks.COCOA;
            case SNOW -> SNOW.contains(block);
            case MUSHROOMS -> MUSHROOMS.contains(block);
            case CACTI -> isDesertPlant(block) || block instanceof FlowerPotBlock pot && isDesertPlant(pot.getPotted());
            case CLAY -> block == Blocks.CLAY || Own.CLAYS.contains(block);
            case RESIN -> block == GTTrees.RUBBER_RESIN_HOLE.get();
            case SOUL_SAND -> state.is(BlockTags.SOUL_FIRE_BASE_BLOCKS);
        };
    }

    /** Also that of seas, rivers and swamps. */
    public static boolean isWater(BlockState state) {
        return state.getFluidState().is(FluidTags.WATER) || state.getFluidState().getType() instanceof WorldFluid fluid && fluid.kind().isWaterlike();
    }

    private static boolean isDesertPlant(Block block) {
        return block == Blocks.CACTUS || GTPlants.flowers().entrySet().stream().anyMatch(flower -> flower.getKey().inDesert() && flower.getValue().get() == block);
    }

    private static boolean isFlower(BlockState state) {
        return state.is(BlockTags.SMALL_FLOWERS) || state.getBlock() instanceof IndicatorFlowerBlock;
    }

    private static boolean visit(Level level, BlockPos pos, BlockState state, Random random) {
        if (state.getBlock() instanceof FlowerPotBlock pot) return isFlower(pot.getPotted().defaultBlockState());
        if (state.getBlock() instanceof DoublePlantBlock) {
            // The original cannot tell the upper half of tall grass and ferns from that of a flower.
            return state.is(BlockTags.TALL_FLOWERS)
                    || (state.is(Blocks.TALL_GRASS) || state.is(Blocks.LARGE_FERN)) && state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER;
        }
        if (!isFlower(state)) return false;
        Block ground = level.getBlockState(pos.below()).getBlock();
        if (ground == state.getBlock() || level.getBlockState(pos.above()).is(state.getBlock())) return false;
        BlockPos next = pos.offset(random.nextInt(5) - 2, random.nextInt(3) - 2, random.nextInt(5) - 2);
        if (!level.isLoaded(next) || !level.getBlockState(next).is(ground)) return true;
        BlockState above = level.getBlockState(next.above());
        boolean isFree = above.isAir() || above.is(Blocks.SHORT_GRASS) || above.is(Blocks.FERN);
        if (isFree && state.canSurvive(level, next.above())) level.setBlock(next.above(), state, Block.UPDATE_ALL);
        return true;
    }
}
