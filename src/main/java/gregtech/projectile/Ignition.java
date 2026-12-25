package gregtech.projectile;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Lights fires where burning ammunition ends up. The original's {@code WD.fire} and {@code WD.burn}. */
public final class Ignition {
    private Ignition() {}

    private static final Direction[] SIDES_FROM_ABOVE = {Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.DOWN};
    private static final Direction[] SIDES_FROM_BELOW = {Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    /** The block itself and its six neighbours, or only the neighbours, in the original's order. */
    public static void burn(Level level, BlockPos pos, boolean withCenter, boolean onlyNearFuel) {
        if (withCenter) fire(level, pos, onlyNearFuel);
        for (Direction side : withCenter ? SIDES_FROM_ABOVE : SIDES_FROM_BELOW) fire(level, pos.relative(side), onlyNearFuel);
    }

    /** Fire in a place that nothing fills, or on a carpet. Without {@code onlyNearFuel} it needs nothing to burn. */
    public static boolean fire(Level level, BlockPos pos, boolean onlyNearFuel) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof BaseFireBlock || state.getFluidState().is(FluidTags.LAVA)) return false;
        if (!state.is(BlockTags.WOOL_CARPETS) && !state.getCollisionShape(level, pos).isEmpty()) return false;
        if (state.getFlammability(level, pos, Direction.UP) > 0 || !onlyNearFuel) return place(level, pos);
        for (Direction side : Direction.values()) {
            BlockPos neighbourPos = pos.relative(side);
            BlockState neighbour = level.getBlockState(neighbourPos);
            if (neighbour.is(Blocks.CHEST) || neighbour.is(Blocks.TRAPPED_CHEST)) return place(level, pos);
            if (neighbour.getFlammability(level, neighbourPos, side.getOpposite()) > 0) return place(level, pos);
        }
        return false;
    }

    private static boolean place(Level level, BlockPos pos) {
        return level.setBlock(pos, BaseFireBlock.getState(level, pos), Block.UPDATE_ALL);
    }
}
