package gregtech.logistics;

import gregtech.machine.extender.ExtenderBlockEntity;
import gregtech.machine.multiblock.MultiblockPartBlockEntity;
import gregtech.machine.multiblock.PartRole.Port;
import gregtech.machine.multiblock.special.LogisticsCoreBlockEntity;
import gregtech.pipe.ConnectorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

/** The blocks that a logistics network consists of, and the way from one to the next. */
public final class LogisticsNodes {
    /**
     * What is on one side of a block.
     *
     * @param side  the side of it that is used
     * @param block null if there is nothing
     */
    public record Neighbour(BlockPos pos, Direction side, @Nullable BlockEntity block) {}

    private LogisticsNodes() {}

    /** Whether it can be a part of a network at all. */
    static boolean isNode(@Nullable BlockEntity block) {
        return block instanceof LogisticsWireBlockEntity || block instanceof LogisticsStorage
                || block instanceof MultiblockPartBlockEntity || block instanceof LogisticsCoreBlockEntity;
    }

    /** Whether the network passes through a side. */
    public static boolean connects(@Nullable BlockEntity block, Direction side) {
        return switch (block) {
            case LogisticsWireBlockEntity wire -> ConnectorBlock.isConnected(wire.getBlockState(), side);
            case LogisticsStorage storage -> storage.connectsToLogistics(side);
            case MultiblockPartBlockEntity part -> part.role().allows(Port.LOGISTICS)
                    && part.main() instanceof LogisticsCoreBlockEntity core && core.formation().isFormed();
            case LogisticsCoreBlockEntity core -> true;
            case null, default -> false;
        };
    }

    /** Whether it belongs to a network. A wire always does, even without a connection. */
    public static boolean connects(@Nullable BlockEntity block) {
        return block instanceof LogisticsWireBlockEntity || Arrays.stream(Direction.values()).anyMatch(side -> connects(block, side));
    }

    /** What is on a side of a block. Universal extenders and bridges lead to what is behind them. */
    static Neighbour next(Level level, BlockPos pos, Direction side) {
        return enter(level, pos.relative(side), side.getOpposite());
    }

    static Neighbour enter(Level level, BlockPos pos, Direction side) {
        BlockEntity block = blockAt(level, pos);
        Direction exit = block instanceof ExtenderBlockEntity extender && extender.modes().relaysEverything() ? extender.targetOf(side) : null;
        if (exit == null) return new Neighbour(pos, side, block);
        BlockPos behind = pos.relative(exit);
        return new Neighbour(behind, exit.getOpposite(), blockAt(level, behind) instanceof ExtenderBlockEntity ? null : blockAt(level, behind));
    }

    private static @Nullable BlockEntity blockAt(Level level, BlockPos pos) {
        return level.isLoaded(pos) ? level.getBlockEntity(pos) : null;
    }
}
