package gregtech.pipe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a pipe looks like on its six sides, packed into one number so that shapes and models can be looked up by it.
 *
 * <p>Every side has five bits: four for the width of the arm in pixels minus one, where 0 means there is none, and one that
 * is set if the end of the arm cannot be seen because the neighbour's arm continues it.
 */
public final class PipeArms {
    private static final int BITS_PER_SIDE = 5;
    private static final int WIDTH_BITS = 0b1111;
    private static final int HIDDEN_END_BIT = 0b10000;
    /** Nothing is as thin as a single sixteenth of a block, so that a whole block fits into four bits. */
    private static final int THINNEST = 1;

    private PipeArms() {}

    /** The arms of a pipe in a world. As in the original, an arm is never wider than the pipe it leads to. */
    public static int find(BlockGetter level, BlockPos pos, BlockState state) {
        ConnectorBlock pipe = (ConnectorBlock) state.getBlock();
        int arms = 0;
        for (Direction side : ConnectorBlock.SIDES) {
            if (!ConnectorBlock.isConnected(state, side)) continue;
            BlockState neighbour = level.getBlockState(pos.relative(side));
            int width = pipe.diameter();
            boolean continues = false;
            if (neighbour.getBlock() instanceof ConnectorBlock other) {
                width = Math.min(width, other.diameter());
                continues = pipe.joins(other) && ConnectorBlock.isConnected(neighbour, side.getOpposite());
            }
            arms |= arm(side, width, continues);
        }
        return arms;
    }

    /** Arms of full width with open ends, for a pipe without a world around it. */
    public static int unattached(BlockState state) {
        int arms = 0;
        for (Direction side : ConnectorBlock.SIDES) {
            if (ConnectorBlock.isConnected(state, side)) arms |= arm(side, ((ConnectorBlock) state.getBlock()).diameter(), false);
        }
        return arms;
    }

    /** @param width in sixteenths of a block */
    public static int arm(Direction side, int width, boolean hiddenEnd) {
        return (width - THINNEST | (hiddenEnd ? HIDDEN_END_BIT : 0)) << side.ordinal() * BITS_PER_SIDE;
    }

    /** The width of an arm in sixteenths of a block, or 0 if there is none. */
    static int width(int arms, Direction side) {
        int bits = arms >> side.ordinal() * BITS_PER_SIDE & WIDTH_BITS;
        return bits == 0 ? 0 : bits + THINNEST;
    }

    static boolean isEndHidden(int arms, Direction side) {
        return (arms >> side.ordinal() * BITS_PER_SIDE & HIDDEN_END_BIT) != 0;
    }
}
