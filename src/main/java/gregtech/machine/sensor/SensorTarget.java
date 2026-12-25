package gregtech.machine.sensor;

import gregtech.cover.Gauge;
import gregtech.machine.extender.Neighbour;
import gregtech.machine.multiblock.MultiblockMain;
import gregtech.machine.multiblock.MultiblockPartBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * What a sensor looks at. Extenders lead to the block behind them, and parts of a large machine to its main block.
 *
 * @param touched       the place that the sensor touches, which is a part if it measures a large machine
 * @param pos           where the measured block is
 * @param side          the side that is measured
 * @param block         null if the block there has none
 * @param elapsedMillis since the last reading
 */
public record SensorTarget(Level level, BlockPos touched, BlockPos pos, Direction side, @Nullable BlockEntity block, long elapsedMillis) {
    /** For blocks that do not have what a sensor measures. */
    public static final Gauge NOTHING = new Gauge(0, 0);

    static SensorTarget of(SensorBlockEntity sensor, long elapsedMillis) {
        Direction side = sensor.getBlockState().getValue(SensorBlock.MEASURED_SIDE);
        return of(sensor.getLevel(), Neighbour.next(sensor.getLevel(), sensor.getBlockPos(), side), elapsedMillis);
    }

    /** What somebody measures who uses an instrument on a block. */
    static SensorTarget of(Level level, BlockPos pos, Direction side) {
        return of(level, Neighbour.enter(level, pos, side), 0);
    }

    private static SensorTarget of(Level level, Neighbour found, long elapsedMillis) {
        if (found.block() instanceof MultiblockPartBlockEntity part && part.main() instanceof MultiblockMain machine && machine instanceof BlockEntity main) {
            return new SensorTarget(level, found.pos(), main.getBlockPos(), found.side(), main, elapsedMillis);
        }
        return new SensorTarget(level, found.pos(), found.pos(), found.side(), found.block(), elapsedMillis);
    }
}
