package gregtech.machine.reactor;

import gregtech.cover.Gauge;
import gregtech.machine.sensor.SensorBlockEntity;
import gregtech.machine.sensor.SensorTarget;
import gregtech.registry.GTReactors;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Older than the other sensors, so worlds know it by a name of its own. It measures right after the reactors, see {@link ReactorTicker}. */
public final class GeigerSensorBlockEntity extends SensorBlockEntity {
    public GeigerSensorBlockEntity(BlockPos pos, BlockState state) {
        super(GTReactors.GEIGER_SENSOR_ENTITY.get(), pos, state);
    }

    @Override
    protected void startMeasuring(ServerLevel server) {
        ReactorTicker.add(server, this);
    }

    @Override
    protected Gauge read(SensorTarget target) {
        if (!(target.block() instanceof ReactorCoreBlockEntity core)) return SensorTarget.NOTHING;
        return new Gauge(core.process().allNeutrons(), core.process().maximumNeutrons());
    }
}
