package gregtech.machine.sensor;

import gregtech.cover.Gauge;
import gregtech.machine.Climate;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.crucible.CastingBlockEntity;
import gregtech.machine.crucible.CrucibleBlockEntity;
import gregtech.machine.crucible.FoundryBlock;
import gregtech.machine.melting.CrucibleProcess;
import gregtech.machine.multiblock.power.LargeBoilerBlockEntity;
import gregtech.machine.multiblock.process.CrucibleSize;
import gregtech.machine.multiblock.special.VonDaGraaggBlockEntity;
import gregtech.machine.multiblock.tank.LargeCrucibleBlockEntity;
import gregtech.machine.steam.BoilerProcess;
import gregtech.machine.steam.SteamBoilerBlockEntity;
import gregtech.material.MaterialUnits;
import gregtech.pipe.FluidPipeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** How hot a block is, and how much pressure there is in it. */
final class HeatReadings {
    private static final long NEXT_TO_FIRE = 273 + 200;
    private static final long NEXT_TO_LAVA = 273 + 500;
    private static final long GIBBL_PER_NUGGET = 1_000;
    private static final long NUGGET = MaterialUnits.UNIT / 9;
    private static final long GIBBL_PER_RANGE = 1_000;
    private static final long LARGEST_RANGE = 256;

    private HeatReadings() {}

    /** In Kelvin. Blocks without a temperature of their own are as warm as the air around them, without a maximum. */
    static Gauge temperature(SensorTarget target) {
        return switch (target.block()) {
            case CrucibleBlockEntity crucible -> temperatureOf(crucible.process());
            case LargeCrucibleBlockEntity crucible -> temperatureOf(crucible.interior().process());
            case CastingBlockEntity mold -> new Gauge(mold.temperature(), ((FoundryBlock) mold.getBlockState().getBlock()).maximumTemperature());
            case FluidPipeBlockEntity pipe -> new Gauge(pipe.temperature(), pipe.type().maxTemperature());
            case null, default -> new Gauge(around(target.level(), target.pos()), 0);
        };
    }

    private static Gauge temperatureOf(CrucibleProcess process) {
        return new Gauge(process.temperature(), process.maximumTemperature());
    }

    private static long around(Level level, BlockPos pos) {
        long temperature = Math.max(Climate.temperature(level, pos), warmthOf(level, pos));
        for (Direction side : Direction.values()) temperature = Math.max(temperature, warmthOf(level, pos.relative(side)));
        return temperature;
    }

    private static long warmthOf(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) return 0;
        BlockState state = level.getBlockState(pos);
        return state.is(Blocks.LAVA) ? NEXT_TO_LAVA : state.is(BlockTags.FIRE) ? NEXT_TO_FIRE : 0;
    }

    static Gauge pressure(SensorTarget target, long gibblPerUnit) {
        Gauge pressure = switch (target.block()) {
            case SteamBoilerBlockEntity boiler -> steamIn(boiler.process());
            case LargeBoilerBlockEntity boiler -> steamIn(boiler.process().process());
            case CrucibleBlockEntity crucible -> contentsOf(crucible.process(), CrucibleSize.SMALL);
            case LargeCrucibleBlockEntity crucible -> contentsOf(crucible.interior().process(), CrucibleSize.LARGE);
            case VonDaGraaggBlockEntity graagg -> new Gauge(GIBBL_PER_RANGE * graagg.process().range(), GIBBL_PER_RANGE * LARGEST_RANGE);
            case FluidPipeBlockEntity pipe -> contentsOf(pipe);
            case BasicMachineBlockEntity machine -> inputsOf(machine);
            case null, default -> SensorTarget.NOTHING;
        };
        return new Gauge(pressure.value() / gibblPerUnit, pressure.maximum() / gibblPerUnit);
    }

    private static Gauge steamIn(BoilerProcess boiler) {
        return new Gauge(boiler.steam(), boiler.capacity());
    }

    private static Gauge contentsOf(CrucibleProcess crucible, CrucibleSize size) {
        return new Gauge(Math.ceilDiv(crucible.contents().total() * GIBBL_PER_NUGGET, NUGGET), Math.ceilDiv(size.capacity() * GIBBL_PER_NUGGET, NUGGET));
    }

    private static Gauge contentsOf(FluidPipeBlockEntity pipe) {
        long amount = 0;
        for (int tank = 0; tank < pipe.type().size().tanks(); tank++) amount += pipe.amountIn(tank);
        return new Gauge(amount, pipe.type().capacity() * pipe.type().size().tanks());
    }

    private static Gauge inputsOf(BasicMachineBlockEntity machine) {
        // Without a side it shows all of its tanks, and those for ingredients come first.
        IFluidHandler tanks = machine.fluidAccess(null);
        if (tanks == null) return SensorTarget.NOTHING;
        long amount = 0;
        long capacity = 0;
        for (int tank = 0; tank < machine.recipes().settings().fluidInputSlots(); tank++) {
            amount += tanks.getFluidInTank(tank).getAmount();
            capacity += tanks.getTankCapacity(tank);
        }
        return new Gauge(amount, capacity);
    }
}
