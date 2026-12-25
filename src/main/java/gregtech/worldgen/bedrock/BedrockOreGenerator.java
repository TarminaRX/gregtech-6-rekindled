package gregtech.worldgen.bedrock;

import gregtech.block.OreBlockTypes;
import gregtech.block.OreKind;
import gregtech.block.RockShape;
import gregtech.block.RockTypes;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTOreBlocks;
import gregtech.registry.GTPlacedRocks;
import gregtech.registry.GTPlants;
import gregtech.registry.GTRocks;
import gregtech.registry.MaterialItemLookup;
import gregtech.worldgen.SeededGenerator;
import gregtech.worldgen.surface.OldBiomeGroup;
import gregtech.worldgen.surface.Surface;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Random;
import java.util.function.Function;

/**
 * An ore in the bedrock, which only a bedrock drill can dig, and what leads to it: a mound of ore right above, trails of small ores up to
 * the level of the sea, and flowers and rocks on the surface.
 *
 * <p>The original counts all heights from the bottom of the world, where the bedrock is. So does this, although other ores stay above the
 * bottom of the old world. The trails got longer, and wander off to the side more seldom to make up for it. So as many as before
 * arrive at the level of the sea, which is about two in three.
 */
public final class BedrockOreGenerator implements SeededGenerator {
    public static final String ORIGINAL_CLASS = "gregapi.worldgen.WorldgenOresBedrock";
    private static final int NETHER = -1;
    private static final int FIRST = 5;
    private static final int LAST = 10;
    /** The mound is widest a few blocks above the bedrock. For each height, the first column and the one behind the last. */
    private static final int[] MOUND_FROM = {5, 4, 2, 1, 0, 2, 5};
    private static final int[] MOUND_TO = {11, 12, 14, 15, 16, 14, 11};
    private static final int CHUNK_EDGE = 15;

    private final String name;
    private final int probability;
    private final Material material;
    private final ItemStack rock;
    private final @Nullable BlockState flower;
    private final Function<Block, BlockState> ore;
    private final Function<Block, BlockState> smallOre;
    private final BlockState oreInBedrock;
    private final BlockState smallOreInBedrock;

    /**
     * @param probability one in so many chunks has it
     * @param flower      the original's name of the flower that grows above it, or null
     * @param ore         finds the ore block for a ground, or null if there is none in it
     */
    public BedrockOreGenerator(String name, int probability, String material, boolean hasRocks, @Nullable String flower, int flowerMeta,
                               Function<Block, BlockState> ore, Function<Block, BlockState> smallOre) {
        // The original has two different ones with the same name.
        this.name = name + "/" + material;
        this.probability = Math.max(1, probability);
        this.material = MaterialCatalog.get().material(material);
        this.ore = ore;
        this.smallOre = smallOre;
        this.flower = flower == null ? null : GTPlants.flower(flower, flowerMeta).defaultBlockState();
        rock = hasRocks ? MaterialItemLookup.stack("oreRaw", this.material, 1) : ItemStack.EMPTY;
        oreInBedrock = inBedrock(OreKind.NORMAL);
        smallOreInBedrock = inBedrock(OreKind.SMALL);
    }

    private BlockState inBedrock(OreKind kind) {
        var block = GTOreBlocks.all().get(OreBlockTypes.get("bedrock", kind)).get(material);
        if (block == null) throw new IllegalStateException("There is no " + material.name() + " in bedrock");
        return block.get().defaultBlockState();
    }

    @Override
    public String name() {
        return name;
    }

    public Material material() {
        return material;
    }

    public @Nullable BlockState flower() {
        return flower;
    }

    /** Whether a chunk has this ore. Uses up the first random number of that chunk. */
    public boolean occurs(Random random) {
        return random.nextInt(probability) == 0;
    }

    @Override
    public void generate(Site site) {
        if (occurs(site.random()) && generateOre(site)) generateIndicators(site);
    }

    /** @return false if there is no bedrock */
    public boolean generateOre(Site site) {
        WorldGenLevel level = site.level();
        Random random = site.random();
        BlockPos corner = site.chunk().getWorldPosition().atY(level.getMinBuildHeight());
        if (!isBedrock(level.getBlockState(corner.offset(8, 0, 8)))) return false;
        boolean isFirst = isFirst(level, corner);

        for (int x = FIRST; x <= LAST; x++) {
            for (int z = FIRST; z <= LAST; z++) {
                BlockState state = choose(random, oreInBedrock, smallOreInBedrock);
                if (state != null) set(level, corner.offset(x, 0, z), state);
            }
        }
        // There has to be at least one.
        set(level, corner.offset(6 + random.nextInt(4), 0, 6 + random.nextInt(4)), oreInBedrock);
        generateMound(level, corner, isFirst, site.dimension() == NETHER, random);
        for (int trails = 5 + random.nextInt(3); trails > 0; trails--) generateTrail(level, corner, Surface.waterLevel(site.dimension()), random);
        return true;
    }

    private static boolean isBedrock(BlockState state) {
        return state.is(Blocks.BEDROCK) || OreInBedrock.is(state);
    }

    /** Two ores can share a chunk. Then the second one must not bury the first. */
    private static boolean isFirst(WorldGenLevel level, BlockPos corner) {
        for (int x = FIRST; x <= LAST; x++) {
            for (int z = FIRST; z <= LAST; z++) {
                if (OreInBedrock.is(level.getBlockState(corner.offset(x, 0, z)))) return false;
            }
        }
        return true;
    }

    private static @Nullable BlockState choose(Random random, @Nullable BlockState ore, @Nullable BlockState small) {
        return switch (random.nextInt(6)) {
            case 0 -> ore;
            case 1, 2 -> small;
            default -> null;
        };
    }

    private void generateMound(WorldGenLevel level, BlockPos corner, boolean isFirst, boolean isNether, Random random) {
        BlockState ground = isNether ? Blocks.NETHERRACK.defaultBlockState() : deepRock();
        for (int y = 1; y < MOUND_FROM.length; y++) {
            for (int x = MOUND_FROM[y]; x < MOUND_TO[y]; x++) {
                for (int z = MOUND_FROM[y]; z < MOUND_TO[y]; z++) {
                    BlockPos pos = corner.offset(x, y, z);
                    Block there = isFirst ? ground.getBlock() : level.getBlockState(pos).getBlock();
                    BlockState state = choose(random, in(ore, there), in(smallOre, there));
                    if (state != null) set(level, pos, state);
                    else if (isFirst) set(level, pos, ground);
                }
            }
        }
    }

    /** A wandering line of small ores. It ends where it leaves the chunk. */
    private void generateTrail(WorldGenLevel level, BlockPos corner, int top, Random random) {
        int x = FIRST + random.nextInt(6);
        int z = FIRST + random.nextInt(6);
        int start = corner.getY() + MOUND_FROM.length;
        int originalLength = top - MOUND_FROM.length;
        for (int y = start; y < top; y++) {
            boolean canWander = random.nextInt(top - start) < originalLength;
            switch (canWander ? random.nextInt(7) : -1) {
                case 0 -> x++;
                case 1 -> x--;
                case 2 -> z++;
                case 3 -> z--;
                default -> {}
            }
            boolean isAtEdge = x <= 0 || x >= CHUNK_EDGE || z <= 0 || z >= CHUNK_EDGE;
            if (isAtEdge || random.nextInt(3) != 0) {
                BlockPos pos = corner.offset(x, 0, z).atY(y);
                BlockState state = in(smallOre, level.getBlockState(pos).getBlock());
                if (state != null) set(level, pos, state);
            }
            if (isAtEdge) return;
        }
    }

    /** Ores in deepslate do not exist in the original without other mods. It uses slate for the deepest rock then, and so do these. */
    private static @Nullable BlockState in(Function<Block, BlockState> ore, Block ground) {
        return ore.apply(ground == Blocks.DEEPSLATE || ground == Blocks.INFESTED_DEEPSLATE ? deepRock().getBlock() : ground);
    }

    private static BlockState deepRock() {
        return GTRocks.rocks().get(RockTypes.get("Slate")).get(RockShape.STONE).get().defaultBlockState();
    }

    private static void set(WorldGenLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }

    /** Densest in the middle: 4 tries in a small square, 8 in one of twice the size around it, and 16 in one of two chunks. */
    private void generateIndicators(Site site) {
        BlockState flower = OldBiomeGroup.WASTELANDS.hasAny(site.biomes()) ? null : this.flower;
        if (flower == null && rock.isEmpty()) return;
        Random random = site.random();
        int lowest = Surface.waterLevel(site.dimension());
        int highest = (lowest - 1) * 2 + 16;
        for (int tries = 4; tries <= 16; tries *= 2) {
            for (int i = 0; i < tries; i++) {
                int x = site.chunk().getMinBlockX() + random.nextInt(tries * 2) + 8 - tries;
                int z = site.chunk().getMinBlockZ() + random.nextInt(tries * 2) + 8 - tries;
                BlockPos ground = Surface.findGround(site.level(), site.dimension(), highest, lowest, x, z);
                if (ground != null) generateIndicator(site.level(), ground, flower, random);
            }
        }
    }

    /** These were all the same block once, and flowers leave them to the rocks. */
    private static boolean isBareSoil(BlockState ground) {
        return ground.is(Blocks.DIRT) || ground.is(Blocks.COARSE_DIRT) || ground.is(Blocks.PODZOL) || ground.is(Blocks.ROOTED_DIRT);
    }

    private void generateIndicator(WorldGenLevel level, BlockPos groundPos, @Nullable BlockState flower, Random random) {
        BlockState ground = level.getBlockState(groundPos);
        BlockPos pos = groundPos.above();
        if (!ground.getFluidState().isEmpty() || !Surface.isReplaceable(level.getBlockState(pos))) return;
        boolean wantsFlower = flower != null && !isBareSoil(ground) && (rock.isEmpty() || random.nextInt(4) > 0);
        if (wantsFlower && flower.canSurvive(level, pos)) {
            Surface.clear(level, pos);
            set(level, pos, flower);
        } else if (!rock.isEmpty() && (Surface.isSoil(ground) || Surface.isSand(ground) || Surface.isRock(ground))) {
            Surface.clear(level, pos);
            GTPlacedRocks.generateRock(level, pos, rock);
        }
    }
}
