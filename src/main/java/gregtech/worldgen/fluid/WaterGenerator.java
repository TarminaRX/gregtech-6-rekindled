package gregtech.worldgen.fluid;

import gregtech.fluid.world.SwampBlock;
import gregtech.fluid.world.WaterlikeBlock;
import gregtech.fluid.world.WorldFluidBlock;
import gregtech.fluid.world.WorldFluidKind;
import gregtech.worldgen.NewChunk;
import gregtech.worldgen.OldWaters;
import gregtech.worldgen.ground.GroundGenerator;
import gregtech.worldgen.ground.Surroundings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Turns the water of a chunk into that of the sea, of a river or of a swamp, down to the first full block.
 *
 * <p>One column with the right biome is enough for the whole chunk, and the sea goes before rivers. Water inside of other blocks, such as
 * kelp, stays what it is. Where nothing can happen, nothing is woken: the original does the same with chunks that only have sea.
 */
public final class WaterGenerator implements GroundGenerator {
    public static final String SEA_CLASS = "gregtech.worldgen.WorldgenOcean";
    public static final String RIVER_CLASS = "gregtech.worldgen.WorldgenRiver";
    public static final String SWAMP_CLASS = "gregtech.worldgen.WorldgenSwamp";
    private static final int FIRST_DELAY = 10;
    private static final int RANDOM_DELAY = 90;

    private final String name;
    private final WorldFluidKind kind;
    private final Set<String> biomes;

    private WaterGenerator(String name, WorldFluidKind kind, Set<String> biomes) {
        this.name = name;
        this.kind = kind;
        this.biomes = biomes;
    }

    public static WaterGenerator sea(String name) {
        return new WaterGenerator(name, WorldFluidKind.SEA, OldWaters.SEA);
    }

    public static WaterGenerator river(String name) {
        return new WaterGenerator(name, WorldFluidKind.RIVER, OldWaters.RIVER);
    }

    public static WaterGenerator swamp(String name) {
        return new WaterGenerator(name, WorldFluidKind.SWAMP, OldWaters.SWAMP);
    }

    @Override
    public void generate(NewChunk chunk) {
        if (!chunk.touches(biomes)) return;
        List<BlockPos> restless = new ArrayList<>();
        chunk.edit(blocks -> {
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) replaceColumn(chunk, blocks, x, z, restless);
            }
        });
        Random random = chunk.random(name);
        restless.stream().filter(pos -> kind == WorldFluidKind.SWAMP || canMove(chunk, pos)).forEach(pos ->
                chunk.level().scheduleTick(pos, kind.block(), FIRST_DELAY + random.nextInt(RANDOM_DELAY)));
    }

    private void replaceColumn(NewChunk chunk, NewChunk.Blocks blocks, int columnX, int columnZ, List<BlockPos> restless) {
        boolean isSwamp = kind == WorldFluidKind.SWAMP;
        boolean takesAnyWater = isSwamp && chunk.isIn(columnX, columnZ, OldWaters.SWAMP);
        int x = chunk.minX() + columnX;
        int z = chunk.minZ() + columnZ;
        BlockState water = kind.block().defaultBlockState();
        BlockState above = Blocks.AIR.defaultBlockState();
        boolean isFirst = true;
        for (int y = chunk.waterLevel(); y > chunk.level().getMinBuildHeight(); y--) {
            BlockState state = blocks.get(x, y, z);
            if (state.is(Blocks.WATER) || takesAnyWater && state.getBlock() instanceof WaterlikeBlock) {
                state = isSwamp ? water.setValue(SwampBlock.DEEP, above.is(water.getBlock())) : water;
                blocks.set(x, y, z, state);
                // Dirty water wakes what is below it by itself, on its way to the ground that it turns into mud.
                if (isSwamp ? isFirst : kind == WorldFluidKind.RIVER || chunk.isAtBorder()) restless.add(new BlockPos(x, y, z));
                isFirst = false;
            } else if (Surroundings.isFull(state)) {
                return;
            }
            above = state;
        }
    }

    /** Whether it touches something to flow into or to take over. Everywhere else a tick would change nothing. */
    private boolean canMove(NewChunk chunk, BlockPos pos) {
        for (Direction side : Direction.values()) {
            if (side == Direction.UP) continue;
            BlockState state = chunk.level().getBlockState(pos.relative(side));
            if (state.is(kind.block())) continue;
            if (WorldFluidBlock.canDisplace(state) || kind == WorldFluidKind.SEA && WaterlikeBlock.isAnyWater(state)) return true;
        }
        return false;
    }
}
