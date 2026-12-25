package gregtech.worldgen;

import gregtech.material.MaterialCatalog;
import gregtech.registry.GTPlacedRocks;
import gregtech.registry.MaterialItemLookup;
import gregtech.worldgen.surface.Surface;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Random;

/** One to three rocks near the height of each large vein, two thirds of which are pieces of its ores. */
final class VeinRocks {
    static final String NAME = "veins.rocks";
    private static final int ABOVE = 25;
    private static final int BELOW = 10;

    private VeinRocks() {}

    /** @param heightRandom gives the same height as for the vein itself */
    static void generate(WorldGenLevel level, ChunkPos chunk, WorldgenData.Generator vein, Random heightRandom, Random random) {
        int distance = vein.distance();
        if (distance > 0 && Math.abs(chunk.getMinBlockX()) <= distance && Math.abs(chunk.getMinBlockZ()) <= distance) return;
        int veinY = vein.minY() + heightRandom.nextInt(vein.maxY() - vein.minY() - 5);
        for (int i = 1 + random.nextInt(3); i > 0; i--) {
            generateOne(level, chunk.getMinBlockX() + random.nextInt(16), chunk.getMinBlockZ() + random.nextInt(16), vein, veinY, random);
        }
    }

    private static void generateOne(WorldGenLevel level, int x, int z, WorldgenData.Generator vein, int veinY, Random random) {
        for (int y = veinY + ABOVE; y >= Math.max(1, veinY - BELOW); y--) {
            BlockPos ground = new BlockPos(x, y, z);
            BlockState state = level.getBlockState(ground);
            if (!state.getFluidState().isEmpty()) return;
            if (!Surface.isFull(state)) continue;
            BlockPos pos = ground.above();
            if (!Surface.isSoil(state) && !Surface.isSand(state) && !Surface.isRock(state) || !Surface.isReplaceable(level.getBlockState(pos))) return;
            Surface.clear(level, pos);
            GTPlacedRocks.generateRock(level, pos, random.nextInt(3) == 0 ? ItemStack.EMPTY : pieceOf(vein, random));
            return;
        }
    }

    private static ItemStack pieceOf(WorldgenData.Generator vein, Random random) {
        String material = switch (random.nextInt(4)) {
            case 0 -> vein.top();
            case 1 -> vein.bottom();
            case 2 -> vein.between();
            default -> vein.spread();
        };
        return MaterialItemLookup.stack("rockGt", MaterialCatalog.get().material(material), 1);
    }
}
