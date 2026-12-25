package gregtech.machine.sensor;

import gregtech.machine.multiblock.MultiblockPartBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Finds a part that belongs to a machine. */
final class MultiblockPartsNear {
    private MultiblockPartsNear() {}

    static BlockPos of(ServerLevel level, BlockPos main) {
        return BlockPos.betweenClosedStream(main.offset(-3, -3, -3), main.offset(3, 3, 3))
                .filter(pos -> level.getBlockEntity(pos) instanceof MultiblockPartBlockEntity part && part.main() != null)
                .map(BlockPos::immutable).findFirst().orElseThrow();
    }
}
