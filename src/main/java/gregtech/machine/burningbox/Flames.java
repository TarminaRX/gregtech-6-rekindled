package gregtech.machine.burningbox;

import gregtech.GregTech;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Fires that machines start, one block at a time. Those of fluids do not reach as far as those of solid fuel. */
public final class Flames {
    private static final int RANGE = 2;

    private Flames() {}

    /**
     * Now and then lights a random spot nearby, if it can burn. The better a machine keeps its heat to itself, the
     * smaller is the danger. It reaches one block down and two up.
     */
    public static void leakFrom(Level level, BlockPos machine, int efficiency) {
        RandomSource random = level.random;
        if (efficiency >= 1 && random.nextInt(efficiency) != 0) return;
        light(level, machine.offset(random.nextInt(2 * RANGE + 1) - RANGE, random.nextInt(2 + RANGE) - 1,
                random.nextInt(2 * RANGE + 1) - RANGE), true);
    }

    /** @return whether there is a new fire */
    public static boolean light(Level level, BlockPos pos, boolean needsFuel) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof BaseFireBlock || state.getFluidState().is(FluidTags.LAVA)) return false;
        if (!state.is(BlockTags.WOOL_CARPETS) && !state.getCollisionShape(level, pos).isEmpty()) return false;
        if (state.getFlammability(level, pos, Direction.UP) <= 0) {
            boolean isOwn = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals(GregTech.MOD_ID);
            if (isOwn || needsFuel && !touchesFuel(level, pos)) return false;
        }
        return level.setBlockAndUpdate(pos, BaseFireBlock.getState(level, pos));
    }

    private static boolean touchesFuel(Level level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockPos neighbourPos = pos.relative(side);
            BlockState neighbour = level.getBlockState(neighbourPos);
            // Chests cannot catch fire themselves, but the original lets fire start next to them.
            if (neighbour.is(Blocks.CHEST) || neighbour.is(Blocks.TRAPPED_CHEST)) return true;
            if (neighbour.getFlammability(level, neighbourPos, side.getOpposite()) > 0) return true;
        }
        return false;
    }
}
