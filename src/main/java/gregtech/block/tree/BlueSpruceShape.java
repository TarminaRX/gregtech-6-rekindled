package gregtech.block.tree;

import gregtech.registry.GTTrees.TreeBlocks;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** A tall cone that covers the soil around it with its needles, which makes podzol of it. */
final class BlueSpruceShape implements TreeShape {
    private static final TreeShape TREE = new CrownedTreeShape(16, 14, 16, 3, -5, Crowns::blueSpruce);
    /** Square of the radius, and how far down the soil can be. */
    private static final int SOIL_AREA = 30;
    private static final int SOIL_RADIUS = 5;
    private static final int SOIL_DEPTH = 3;

    @Override
    public boolean grow(GrowingSpace space, TreeBlocks blocks, RandomSource random) {
        if (!TREE.grow(space, blocks, random)) return false;
        for (int x = -SOIL_RADIUS; x <= SOIL_RADIUS; x++) {
            for (int z = -SOIL_RADIUS; z <= SOIL_RADIUS; z++) {
                if ((x != 0 || z != 0) && x * x + z * z <= SOIL_AREA) coverSoil(space, x, z);
            }
        }
        return true;
    }

    /** Whatever lies on the soil protects it, even grass. */
    private static void coverSoil(GrowingSpace space, int x, int z) {
        for (int depth = 0; depth <= SOIL_DEPTH; depth++) {
            BlockState state = space.at(x, -depth, z);
            if (state.isAir()) continue;
            if (state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL) || state.is(Blocks.GRASS_BLOCK)) {
                space.place(x, -depth, z, Blocks.PODZOL.defaultBlockState());
            }
            return;
        }
    }
}
