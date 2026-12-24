package gregtech.machine.tank;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Pours water into a vanilla cauldron, which only knows three levels. */
final class CauldronFilling {
    /** What it takes to raise the water by one, two or three levels. */
    private static final int[] AMOUNTS = {0, 334, 667, 1000};
    private static final int FULL = LayeredCauldronBlock.MAX_FILL_LEVEL;

    private CauldronFilling() {}

    /** @return how much of the water was used, which is 0 if this is not a cauldron or if it is full */
    static int fill(Level level, BlockPos pos, int available) {
        BlockState state = level.getBlockState(pos);
        boolean hasWater = state.is(Blocks.WATER_CAULDRON);
        if (!hasWater && !state.is(Blocks.CAULDRON)) return 0;
        int present = hasWater ? state.getValue(LayeredCauldronBlock.LEVEL) : 0;
        for (int added = FULL - present; added > 0; added--) {
            if (available < AMOUNTS[added]) continue;
            level.setBlockAndUpdate(pos, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, present + added));
            return AMOUNTS[added];
        }
        return 0;
    }
}
