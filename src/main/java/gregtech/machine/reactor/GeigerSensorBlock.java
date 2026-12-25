package gregtech.machine.reactor;

import gregtech.machine.sensor.SensorBlock;
import gregtech.machine.sensor.SensorType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The sensor for the neutrons in a reactor core. */
public final class GeigerSensorBlock extends SensorBlock {
    public GeigerSensorBlock() {
        super(SensorType.GEIGER_COUNTER);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GeigerSensorBlockEntity(pos, state);
    }
}
