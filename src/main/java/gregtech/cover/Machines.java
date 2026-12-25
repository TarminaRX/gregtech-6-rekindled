package gregtech.cover;

import gregtech.energy.EnergyItem;
import gregtech.machine.MachineBlockEntity;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.basic.MachineActivity;
import gregtech.machine.burningbox.SolidBurningBoxBlock;
import gregtech.machine.burningbox.SolidBurningBoxBlockEntity;
import gregtech.machine.electric.BatteryBoxBlockEntity;
import gregtech.machine.electric.ElectricConverterBlockEntity;
import gregtech.machine.electric.ElectricEngineBlockEntity;
import gregtech.machine.multiblock.MultiblockPartBlockEntity;
import gregtech.machine.multiblock.power.LargeBoilerBlockEntity;
import gregtech.machine.multiblock.power.LargeConverterBlock;
import gregtech.machine.multiblock.power.LargeConverterBlockEntity;
import gregtech.machine.multiblock.power.LargeHeatExchangerBlockEntity;
import gregtech.machine.multiblock.process.BedrockDrillProcess;
import gregtech.machine.multiblock.process.VonDaGraaggProcess;
import gregtech.machine.multiblock.special.BedrockDrillBlockEntity;
import gregtech.machine.multiblock.special.LightningRodBlockEntity;
import gregtech.machine.multiblock.special.LogisticsCoreBlockEntity;
import gregtech.machine.multiblock.special.VonDaGraaggBlockEntity;
import gregtech.machine.processing.MachineProcess;
import gregtech.machine.rotation.AxleBlock;
import gregtech.machine.rotation.AxleBlockEntity;
import gregtech.machine.rotation.GearboxBlockEntity;
import gregtech.machine.rotation.RotationConverterBlockEntity;
import gregtech.machine.rotation.SteamTurbineBlockEntity;
import gregtech.machine.steam.SteamBoilerBlockEntity;
import gregtech.machine.steam.SteamEngineBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * What covers can find out about machines, and switch on them.
 *
 * <p>A block entity can implement {@link Switchable}, {@link MachineStatus}, {@link EnergyStore} and {@link ProgressSource}
 * itself. The others here know nothing about covers.
 */
final class Machines {
    private static final int BATTERY_BOX_TICKS = 320;
    private static final int GRAAGG_RANGE = 256;
    private static final long DRILL_CAPACITY = 40_000;

    private Machines() {}

    /** Null if it cannot be switched off. */
    static @Nullable Switchable switchOf(@Nullable BlockEntity block) {
        return switch (block) {
            case Switchable machine -> machine;
            case LargeConverterBlockEntity converter -> new Switchable() {
                @Override
                public boolean isSwitchedOn() {
                    return !converter.isStopped();
                }

                @Override
                public void switchOn(boolean on) {
                    converter.setStopped(!on);
                }
            };
            // Any part of a large machine passes this on.
            case MultiblockPartBlockEntity part when part.main() instanceof BlockEntity main && !(main instanceof MultiblockPartBlockEntity) -> switchOf(main);
            case null, default -> null;
        };
    }

    /** What is left of a machine that has no more to tell. */
    private record Status(boolean couldWork, boolean hasPower, boolean isWorking, int answers) implements MachineStatus {
        /** For those that turn one kind of energy into another and would always like to. */
        static Status ofConverter(boolean isActive) {
            return new Status(true, isActive, isActive, 3);
        }

        @Override
        public boolean hasSucceeded() {
            return false;
        }
    }

    /** Null if it has nothing to tell. */
    static @Nullable MachineStatus statusOf(@Nullable BlockEntity block) {
        return switch (block) {
            case BasicMachineBlockEntity machine -> new RunningMachine(machine);
            case MachineStatus status -> status;
            case SteamEngineBlockEntity engine -> Status.ofConverter(engine.process().isActive());
            case ElectricEngineBlockEntity engine -> Status.ofConverter(engine.process().isActive());
            case ElectricConverterBlockEntity converter -> Status.ofConverter(converter.process().isActive());
            case RotationConverterBlockEntity converter -> Status.ofConverter(converter.process().isActive());
            case SteamTurbineBlockEntity turbine -> Status.ofConverter(turbine.process().isActive());
            case LargeConverterBlockEntity converter -> Status.ofConverter(converter.getBlockState().getValue(LargeConverterBlock.ACTIVE));
            case GearboxBlockEntity gearbox ->
                    new Status(gearbox.process().fits(), gearbox.process().isMoving(), gearbox.process().isMoving(), 3);
            case LargeHeatExchangerBlockEntity exchanger ->
                    new Status(exchanger.process().isActive(), exchanger.process().isActive(), exchanger.process().isActive(), 3);
            case SolidBurningBoxBlockEntity box -> {
                boolean isBurning = box.getBlockState().getValue(SolidBurningBoxBlock.LIT);
                yield new Status(isBurning || hasFuel(box), isBurning, isBurning, 3);
            }
            case BedrockDrillBlockEntity drill -> new Status(drill.isComplete() && hasLubricant(drill), false, false, 1);
            case null, default -> null;
        };
    }

    /** Basic machines tell everything themselves, but not whether they only wait for something to do. */
    private record RunningMachine(BasicMachineBlockEntity machine) implements MachineStatus {
        @Override
        public boolean couldWork() {
            return machine.couldWork();
        }

        @Override
        public boolean hasPower() {
            return machine.activity() != MachineActivity.INACTIVE;
        }

        @Override
        public boolean isWorking() {
            return machine.isWorking();
        }

        @Override
        public boolean hasSucceeded() {
            return machine.hasSucceeded();
        }
    }

    private static boolean hasFuel(MachineBlockEntity box) {
        return box.inventory().getStackInSlot(SolidBurningBoxBlockEntity.ASH_SLOT).isEmpty()
                && !box.inventory().getStackInSlot(SolidBurningBoxBlockEntity.FUEL_SLOT).isEmpty();
    }

    private static boolean hasLubricant(BedrockDrillBlockEntity drill) {
        return drill.fluidAccess(null).getFluidInTank(0).getAmount() >= BedrockDrillProcess.LUBRICANT_PER_PIECE;
    }

    /** Null if it holds none that anybody could measure. */
    static @Nullable Gauge energyOf(@Nullable BlockEntity block, Direction side) {
        return switch (block) {
            case EnergyStore store -> store.storedEnergy(side);
            case SteamBoilerBlockEntity boiler -> new Gauge(boiler.process().heat(), boiler.process().capacity());
            case LargeBoilerBlockEntity boiler -> new Gauge(boiler.process().process().heat(), boiler.process().process().capacity());
            case SteamEngineBlockEntity engine -> new Gauge(engine.process().energy(), engine.process().capacity());
            case BatteryBoxBlockEntity box -> batteriesIn(box);
            case LightningRodBlockEntity rod -> new Gauge(rod.process().energy(), rod.process().capacity());
            case VonDaGraaggBlockEntity graagg -> new Gauge(graagg.process().energy(), VonDaGraaggProcess.INPUT.maximum());
            case LogisticsCoreBlockEntity core -> new Gauge(core.process().energy(), core.processors().capacity());
            case BedrockDrillBlockEntity drill -> new Gauge(drill.process().energy(), DRILL_CAPACITY);
            case null, default -> null;
        };
    }

    private static Gauge batteriesIn(BatteryBoxBlockEntity box) {
        long stored = 0;
        long capacity = 0;
        for (int slot = 0; slot < box.inventory().getSlots(); slot++) {
            ItemStack stack = box.inventory().getStackInSlot(slot);
            if (!(stack.getItem() instanceof EnergyItem battery)) continue;
            stored += battery.stored(stack);
            capacity += battery.capacity(stack);
        }
        return new Gauge(stored, capacity);
    }

    /** Null if it makes none. */
    static @Nullable Gauge progressOf(@Nullable BlockEntity block) {
        return switch (block) {
            case ProgressSource source -> source.progress();
            case BasicMachineBlockEntity machine -> progressOf(machine);
            case BatteryBoxBlockEntity box -> new Gauge(box.process().energy(),
                    box.process().input().recommended() * BATTERY_BOX_TICKS * box.inventory().getSlots());
            case AxleBlockEntity axle -> new Gauge(axle.energyLastTick(), ((AxleBlock) axle.getBlockState().getBlock()).type().maximumPower());
            case VonDaGraaggBlockEntity graagg -> new Gauge(graagg.process().range(), GRAAGG_RANGE);
            case null, default -> null;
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
