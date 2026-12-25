package gregtech.machine.sensor;

import gregtech.cover.Gauge;
import gregtech.machine.rotation.AxleBlock;
import gregtech.machine.rotation.AxleBlockEntity;
import gregtech.machine.rotation.AxleType;
import gregtech.machine.rotation.GearboxBlockEntity;
import gregtech.wire.WireBlock;
import gregtech.wire.WireBlockEntity;
import gregtech.wire.WireType;
import gregtech.wire.laser.LaserWireBlockEntity;

/** What goes through wires and axles in a tick. */
final class PowerReadings {
    private static final int GEARBOX_PACKETS = 16;
    /** Laser fiber stands any amount. This is the highest number on a display. */
    private static final int HIGHEST = 0xFFFF;

    private PowerReadings() {}

    static Gauge electricity(SensorTarget target) {
        if (!(target.block() instanceof WireBlockEntity wire)) return SensorTarget.NOTHING;
        WireType type = ((WireBlock) wire.getBlockState().getBlock()).type();
        return new Gauge(wire.powerLastTick(), type.amperage() * type.voltage());
    }

    static Gauge rotation(SensorTarget target) {
        return switch (target.block()) {
            case AxleBlockEntity axle -> {
                AxleType type = ((AxleBlock) axle.getBlockState().getBlock()).type();
                yield new Gauge(axle.energyLastTick(), type.maximumPower() * type.maximumSpeed());
            }
            case GearboxBlockEntity gearbox -> new Gauge(gearbox.process().energyLastTick(), gearbox.process().maximumSpeed() * GEARBOX_PACKETS);
            case null, default -> SensorTarget.NOTHING;
        };
    }

    static Gauge light(SensorTarget target) {
        return target.block() instanceof LaserWireBlockEntity wire ? new Gauge(wire.powerLastTick(), HIGHEST) : SensorTarget.NOTHING;
    }
}
