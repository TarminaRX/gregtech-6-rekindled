package gregtech.worldgen;

import gregtech.block.RockOreType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Random;

/** Two sheets of quartz in the nether, one block thick. Their height changes from cell to cell of the noise. */
final class NetherQuartzGenerator implements OreGenerator {
    static final String ORIGINAL_CLASS = "gregtech.worldgen.nether.WorldgenNetherQuartz";
    private static final int LOWEST = 40;
    /** Many of these are above the nether, so there are gaps in the sheets. */
    private static final int HEIGHTS = 200;
    private static final int[] NOISE_HEIGHTS = {0, 64};

    private final BlockState quartz = OriginalBlocks.stateOf(RockOreType.ORIGINAL_ID, 8);

    @Override
    public void generate(ChunkBlocks blocks, LayerNoise noise, Random random) {
        for (int x = blocks.minX(); x < blocks.minX() + 16; x++) {
            for (int z = blocks.minZ(); z < blocks.minZ() + 16; z++) {
                for (int noiseY : NOISE_HEIGHTS) {
                    int y = LOWEST + noise.choose(x, noiseY, z, HEIGHTS);
                    if (blocks.get(x, y, z).is(Blocks.NETHERRACK)) blocks.set(x, y, z, quartz);
                }
            }
        }
    }
}
