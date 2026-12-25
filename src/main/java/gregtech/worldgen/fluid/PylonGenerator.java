package gregtech.worldgen.fluid;

import gregtech.fluid.world.WaterlikeBlock;
import gregtech.worldgen.NewChunk;
import gregtech.worldgen.ground.GroundGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Random;
import java.util.Set;

/** Pylons of prismarine that float in some parts of the deep sea. The original has blocks of its own for what is in vanilla today. */
public final class PylonGenerator implements GroundGenerator {
    public static final String ORIGINAL_CLASS = "gregtech.worldgen.WorldgenDeepOcean";
    private static final Set<String> DEEP_SEA = Set.of("deep ocean");
    private static final int NOISE_HEIGHT = 32;
    private static final int AREAS = 16;
    private static final int FIRST_DARK = 12;
    private static final int FIRST_LIGHT = 14;
    /** How far a pylon reaches up and down. */
    private static final int LENGTH = 11;

    private final String name;

    public PylonGenerator(String name) {
        this.name = name;
    }

    @Override
    public void generate(NewChunk chunk) {
        if (!chunk.touches(DEEP_SEA)) return;
        Random random = chunk.random(name);
        BlockPos center = new BlockPos(chunk.minX() + 3 + random.nextInt(9), 30 + random.nextInt(9), chunk.minZ() + 3 + random.nextInt(9));
        int area = chunk.noise(chunk.minX() + 8, NOISE_HEIGHT, chunk.minZ() + 8, AREAS);
        if (area < FIRST_DARK || !WaterlikeBlock.isAnyWater(chunk.level().getBlockState(center))) return;
        BlockState prismarine = (area < FIRST_LIGHT ? Blocks.DARK_PRISMARINE : Blocks.PRISMARINE).defaultBlockState();
        for (int height = 0; height < LENGTH; height++) {
            int radius = height < 2 ? 3 : height < 5 ? 2 : height < 8 ? 1 : 0;
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, 0, -radius), center.offset(radius, 0, radius))) {
                chunk.level().setBlock(pos.above(height), prismarine, Block.UPDATE_CLIENTS);
                chunk.level().setBlock(pos.below(height), prismarine, Block.UPDATE_CLIENTS);
            }
        }
    }
}
