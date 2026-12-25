package gregtech.machine.extender;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * What is on one side of a block. Universal extenders and bridges lead to what is behind them.
 *
 * @param side  the side of it that is used
 * @param block null if there is nothing
 */
public record Neighbour(BlockPos pos, Direction side, @Nullable BlockEntity block) {
    public static Neighbour next(Level level, BlockPos pos, Direction side) {
        return enter(level, pos.relative(side), side.getOpposite());
    }

    /** The same, as seen from the block next to it. */
    public static Neighbour enter(Level level, BlockPos pos, Direction side) {
        BlockEntity block = blockAt(level, pos);
        Direction exit = block instanceof ExtenderBlockEntity extender && extender.modes().relaysEverything() ? extender.targetOf(side) : null;
        if (exit == null) return new Neighbour(pos, side, block);
        BlockPos behind = pos.relative(exit);
        BlockEntity blockBehind = blockAt(level, behind);
        return new Neighbour(behind, exit.getOpposite(), blockBehind instanceof ExtenderBlockEntity ? null : blockBehind);
    }

    private static @Nullable BlockEntity blockAt(Level level, BlockPos pos) {
        return level.isLoaded(pos) ? level.getBlockEntity(pos) : null;
    }
}
