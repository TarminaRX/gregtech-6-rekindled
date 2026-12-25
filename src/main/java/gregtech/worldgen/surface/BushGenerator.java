package gregtech.worldgen.surface;

import gregtech.block.plant.Berry;
import gregtech.block.plant.BerryBushBlock;
import gregtech.block.plant.BerryBushBlockEntity;
import gregtech.block.plant.BushPart;
import gregtech.registry.GTBushes;
import gregtech.worldgen.BushKinds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Random;
import java.util.Set;

/** Berry bushes with ripe berries in woods and plains. Large ones have up to five middles. */
public final class BushGenerator extends OnSurfaceGenerator {
    public static final String ORIGINAL_CLASS = "gregtech.worldgen.WorldgenBushes";
    /** Those of the original's {@code BIOMES_FROZEN} that also count as woods or plains. */
    private static final Set<String> FROZEN = Set.of("snow forest", "tundra");
    private static final List<Direction> NEIGHBORS = List.of(Direction.WEST, Direction.EAST, Direction.NORTH, Direction.SOUTH);
    private static final List<Direction> TWIGS = List.of(Direction.EAST, Direction.WEST, Direction.SOUTH, Direction.NORTH, Direction.UP);
    /** The only dimension with bushes. */
    private static final int OVERWORLD = 0;
    private static final int RIPE = 3;

    public BushGenerator(String name, int amount, int probability) {
        super(name, amount, probability);
    }

    @Override
    int multiplier(Set<String> biomes) {
        return biomes.stream().filter(biome -> !FROZEN.contains(biome)).map(Set::of)
                .anyMatch(biome -> OldBiomeGroup.PLAINS.hasAny(biome) || OldBiomeGroup.WOODS.hasAny(biome)) ? 1 : 0;
    }

    @Override
    void place(WorldGenLevel level, BlockPos ground, BlockState state, Random random) {
        BlockPos middle = ground.above();
        if (!canPlaceMiddle(level, middle)) return;
        int kind = BushKinds.choose(level, OVERWORLD, ground.getX(), ground.getZ(), Berry.wild().size());
        Item berry = Berry.wild().get(kind).item();
        placeMiddle(level, middle, berry);
        for (Direction side : NEIGHBORS) {
            BlockPos next = middle.relative(side);
            if (!random.nextBoolean() || !canPlaceMiddle(level, next)) continue;
            placeMiddle(level, next, berry);
            placeTwigs(level, next, berry);
        }
        placeTwigs(level, middle, berry);
    }

    private static boolean canPlaceMiddle(WorldGenLevel level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(GTBushes.PLANTABLE_GREENS) && Surface.isReplaceable(level.getBlockState(pos));
    }

    /** Its shade turns grass into dirt. */
    private static void placeMiddle(WorldGenLevel level, BlockPos pos, Item berry) {
        if (level.getBlockState(pos.below()).is(Blocks.GRASS_BLOCK)) level.setBlock(pos.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        place(level, pos, BushPart.MIDDLE, berry);
    }

    private static void placeTwigs(WorldGenLevel level, BlockPos middle, Item berry) {
        for (Direction side : TWIGS) {
            BlockPos pos = middle.relative(side);
            if (Surface.isReplaceable(level.getBlockState(pos))) place(level, pos, BushPart.withMiddleOn(side.getOpposite()), berry);
        }
    }

    private static void place(WorldGenLevel level, BlockPos pos, BushPart part, Item berry) {
        Surface.clear(level, pos);
        level.setBlock(pos, GTBushes.BUSH.get().defaultBlockState().setValue(BerryBushBlock.PART, part).setValue(BerryBushBlock.STAGE, RIPE), Block.UPDATE_CLIENTS);
        if (level.getBlockEntity(pos) instanceof BerryBushBlockEntity bush) bush.setBerry(berry);
    }
}
