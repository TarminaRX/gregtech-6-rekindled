package gregtech.worldgen.ground;

import gregtech.registry.GTGround;
import gregtech.worldgen.NewChunk;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Red clay in the netherrack a little above the sea of lava, in one of eight areas. */
final class NetherClayGenerator implements GroundGenerator {
    static final String ORIGINAL_CLASS = "gregtech.worldgen.nether.WorldgenNetherClay";
    private static final int NOISE_HEIGHT = 42;
    private static final int AREAS = 8;
    private static final int LOWEST = 2;
    private static final int HIGHEST = 3;

    @Override
    public void generate(NewChunk chunk) {
        BlockState clay = GTGround.RED_CLAY.block().get().defaultBlockState();
        chunk.edit(blocks -> {
            for (int x = chunk.minX(); x < chunk.minX() + 16; x++) {
                for (int z = chunk.minZ(); z < chunk.minZ() + 16; z++) {
                    if (chunk.noise(x, NOISE_HEIGHT, z, AREAS) != 0) continue;
                    for (int y = chunk.waterLevel() + LOWEST; y <= chunk.waterLevel() + HIGHEST; y++) {
                        if (blocks.get(x, y, z).is(Blocks.NETHERRACK)) blocks.set(x, y, z, clay);
                    }
                }
            }
        });
    }
}
