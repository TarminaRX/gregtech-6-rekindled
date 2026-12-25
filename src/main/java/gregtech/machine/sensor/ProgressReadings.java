package gregtech.machine.sensor;

import gregtech.cover.Gauge;
import gregtech.cover.ProgressSource;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.electric.BatteryBoxBlockEntity;
import gregtech.machine.multiblock.special.VonDaGraaggBlockEntity;
import gregtech.machine.processing.MachineProcess;
import gregtech.machine.storage.mass.MassStorageBlockEntity;
import gregtech.mixin.BaseSpawnerAccessor;
import gregtech.pipe.FluidPipeBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;

/** How far a machine has got with its job, or how full a block is that has none. */
final class ProgressReadings {
    private static final long LARGEST_RANGE = 256;

    private ProgressReadings() {}

    static Gauge progress(SensorTarget target) {
        return switch (target.block()) {
            // Also item pipes, wires, axles and barrels.
            case ProgressSource source -> source.progress();
            case BasicMachineBlockEntity machine -> progressOf(machine);
            case BatteryBoxBlockEntity box -> new Gauge(box.process().energy(), box.process().capacity());
            case VonDaGraaggBlockEntity graagg -> new Gauge(graagg.process().range(), LARGEST_RANGE);
            case FluidPipeBlockEntity pipe -> new Gauge(pipe.movedLastTick(), pipe.type().capacity() * pipe.type().size().tanks());
            case MassStorageBlockEntity storage -> new Gauge(storage.amount(), storage.block().capacity());
            // The ticks until something spawns.
            case SpawnerBlockEntity spawner -> new Gauge(((BaseSpawnerAccessor) spawner.getSpawner()).gregtech$spawnDelay(), Long.MAX_VALUE);
            case null, default -> SensorTarget.NOTHING;
        };
    }

    /** In ticks at full power. A job that is done counts as full for a moment. */
    private static Gauge progressOf(BasicMachineBlockEntity machine) {
        MachineProcess.State state = machine.process().state();
        long perTick = Math.max(1, state.energyPerTick());
        long maximum = Math.max(1, Math.ceilDiv(state.requiredEnergy(), perTick));
        return new Gauge(machine.hasSucceeded() ? maximum : Math.ceilDiv(state.progress(), perTick), maximum);
    }
}
