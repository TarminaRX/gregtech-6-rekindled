package gregtech.block.litter;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Random;

/** The box of a thing on the ground, in sixteenths of a block. Every place has its own, as in the original. */
public record LitterShape(int minX, int minZ, int maxX, int maxY, int maxZ) {
    private static final int STICK_THICKNESS = 2;
    private static final int STICK_LENGTH = 14;

    static LitterShape ofRock(BlockPos pos) {
        Random random = randomOf(pos);
        int minX = 4 + random.nextInt(4);
        int minZ = 4 + random.nextInt(4);
        int maxX = 12 - random.nextInt(4);
        int maxZ = 12 - random.nextInt(4);
        return new LitterShape(minX, minZ, maxX, 1 + random.nextInt(4), maxZ);
    }

    static LitterShape ofStick(BlockPos pos) {
        Random random = randomOf(pos);
        // Not simply true or false, because the first of those hardly changes from one place to the next.
        if (random.nextInt(1_000_000) < 500_000) {
            int x = random.nextInt(15);
            int z = random.nextInt(3);
            return new LitterShape(x, z, x + STICK_THICKNESS, STICK_THICKNESS, z + STICK_LENGTH);
        }
        int x = random.nextInt(3);
        int z = random.nextInt(15);
        return new LitterShape(x, z, x + STICK_LENGTH, STICK_THICKNESS, z + STICK_THICKNESS);
    }

    private static Random randomOf(BlockPos pos) {
        return new Random(pos.getX() ^ pos.getY() ^ pos.getZ());
    }

    VoxelShape toVoxels() {
        return Block.box(minX, 0, minZ, maxX, maxY, maxZ);
    }
}
