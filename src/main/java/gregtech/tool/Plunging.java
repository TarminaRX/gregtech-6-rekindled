package gregtech.tool;

import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.multiblock.power.LargeGasTurbineBlockEntity;
import gregtech.machine.multiblock.power.LargeSteamTurbineBlockEntity;
import gregtech.machine.multiblock.special.BedrockDrillBlockEntity;
import gregtech.machine.multiblock.tank.LargeTankBlockEntity;
import gregtech.machine.tank.BarrelBlockEntity;
import gregtech.pipe.FluidPipeBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** What a plunger does to blocks that are no {@link Plungeable}. The fluid is gone for good. */
final class Plunging {
    private static final int BUCKET = FluidType.BUCKET_VOLUME;

    private Plunging() {}

    /**
     * Empties a block of this mod.
     *
     * @return how much went away, which is also how much effort it took
     */
    static long empty(BlockEntity block) {
        long emptied = block instanceof Plungeable plungeable ? plungeable.plunge() : emptyKnown(block);
        if (emptied > 0) block.setChanged();
        return emptied;
    }

    private static long emptyKnown(BlockEntity block) {
        return switch (block) {
            // Everything in all of its tanks.
            case FluidPipeBlockEntity pipe -> emptyAll(pipe.access(null));
            case BedrockDrillBlockEntity drill -> emptyAll(drill.fluidAccess(null));
            // A bucket at a time, results first.
            case LargeTankBlockEntity tank -> emptyFirst(tank.fluidAccess(null));
            case BarrelBlockEntity barrel when barrel.fluidAccess(null) != null -> emptyFirst(barrel.fluidAccess(null));
            case BasicMachineBlockEntity machine -> emptyFirst(machine.fittingFluids(Direction.UP));
            case LargeSteamTurbineBlockEntity turbine -> turbine.process().plunge();
            case LargeGasTurbineBlockEntity turbine -> turbine.process().plunge();
            default -> 0;
        };
    }

    private static long emptyAll(IFluidHandler tanks) {
        long emptied = 0;
        for (int tank = 0; tank < tanks.getTanks(); tank++) {
            // One stack can be less than what is in the largest pipes.
            for (FluidStack left = tanks.getFluidInTank(tank); !left.isEmpty(); left = tanks.getFluidInTank(tank)) {
                int drained = tanks.drain(left, FluidAction.EXECUTE).getAmount();
                if (drained <= 0) break;
                emptied += drained;
            }
        }
        return emptied;
    }

    private static long emptyFirst(IFluidHandler tanks) {
        for (int tank = 0; tank < tanks.getTanks(); tank++) {
            FluidStack content = tanks.getFluidInTank(tank);
            if (content.isEmpty()) continue;
            int drained = tanks.drain(content.copyWithAmount(Math.min(BUCKET, content.getAmount())), FluidAction.EXECUTE).getAmount();
            if (drained > 0) return drained;
        }
        return 0;
    }

    /** Takes a bucket out of anything that gives fluid on any side, also of other mods. @return whether there was any */
    static boolean drainAnything(BlockEntity block) {
        for (Direction side : Direction.values()) {
            IFluidHandler tank = block.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, block.getBlockPos(), block.getBlockState(), block, side);
            if (tank != null && !tank.drain(BUCKET, FluidAction.EXECUTE).isEmpty()) return true;
        }
        return false;
    }
}
