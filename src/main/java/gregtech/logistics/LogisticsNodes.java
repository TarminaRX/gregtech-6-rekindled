package gregtech.logistics;

import gregtech.machine.multiblock.MultiblockPartBlockEntity;
import gregtech.machine.multiblock.PartRole.Port;
import gregtech.machine.multiblock.special.LogisticsCoreBlockEntity;
import gregtech.pipe.ConnectorBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

/** The blocks that a logistics network consists of, and where they connect. */
public final class LogisticsNodes {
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
}
