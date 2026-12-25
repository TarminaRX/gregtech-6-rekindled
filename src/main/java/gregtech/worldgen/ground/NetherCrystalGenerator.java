package gregtech.worldgen.ground;

import gregtech.registry.GTGround;
import gregtech.worldgen.NewChunk;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Random;

/** Clusters of crystals that hang from the ceiling of the nether and grow like those of glowstone. */
final class NetherCrystalGenerator implements GroundGenerator {
    static final String ORIGINAL_CLASS = "gregtech.worldgen.nether.WorldgenNetherCrystals";
    private static final int NOISE_HEIGHT = 360;
    private static final int LEAST_ROOM = 10;
    private static final int TRIES = 1500;
    private static final int WIDTH = 8;
    private static final int LENGTH = 12;

    private final String name;

    NetherCrystalGenerator(OriginalGenerator original) {
        name = original.name();
    }

    @Override
    public void generate(NewChunk chunk) {
        Random random = chunk.random(name);
        if (random.nextBoolean()) return;
        WorldGenLevel level = chunk.level();
        int x = chunk.minX() + random.nextInt(16);
        int z = chunk.minZ() + random.nextInt(16);
        int kind = chunk.noise(x / 2, NOISE_HEIGHT, z / 2, GTGround.CRYSTAL_ORES.size());
        BlockState crystal = GTGround.CRYSTAL_ORES.get(kind).block().get().defaultBlockState();

        BlockPos.MutableBlockPos ceiling = new BlockPos.MutableBlockPos(x, chunk.waterLevel() + 1, z);
        while (ceiling.getY() < level.getMaxBuildHeight() && level.isEmptyBlock(ceiling)) ceiling.move(Direction.UP);
        BlockState rock = level.getBlockState(ceiling);
        if (rock.is(Blocks.NETHER_BRICKS) || !Surroundings.isRock(rock)) return;
        BlockPos root = ceiling.below();
        if (root.getY() - LEAST_ROOM < chunk.waterLevel()) return;

        level.setBlock(root, crystal, Block.UPDATE_CLIENTS);
        for (int i = 0; i < TRIES; i++) {
            BlockPos pos = root.offset(random.nextInt(WIDTH) - random.nextInt(WIDTH), -random.nextInt(LENGTH), random.nextInt(WIDTH) - random.nextInt(WIDTH));
            if (level.isEmptyBlock(pos) && touchesOne(level, pos)) level.setBlock(pos, crystal, Block.UPDATE_CLIENTS);
        }
    }

    private static boolean touchesOne(WorldGenLevel level, BlockPos pos) {
        int count = 0;
        for (Direction side : Direction.values()) {
            BlockState state = level.getBlockState(pos.relative(side));
            if (GTGround.isCrystal(state)) count++;
        }
        return count == 1;
    }
}
