package gregtech.machine.tank;

import gregtech.registry.GTFluids;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.fluids.FluidStack;

/** Which dangerous fluids a container can handle. */
record FluidLimits(boolean gasProof, boolean acidProof, boolean plasmaProof, boolean magicProof) {
    static FluidLimits read(CompoundTag parameters) {
        return new FluidLimits(parameters.getBoolean("gt.gasproof"), parameters.getBoolean("gt.acidproof"),
                parameters.getBoolean("gt.plasmaproof"), parameters.getBoolean("gt.magicproof"));
    }

    boolean allows(FluidStack fluid) {
        return allowsMagic(fluid) && allowsAcid(fluid) && allowsPlasma(fluid) && allowsGas(fluid);
    }

    boolean allowsMagic(FluidStack fluid) {
        return magicProof || !GTFluids.is(fluid.getFluid(), "MAGIC");
    }

    boolean allowsAcid(FluidStack fluid) {
        return acidProof || !GTFluids.is(fluid.getFluid(), "ACID");
    }

    boolean allowsPlasma(FluidStack fluid) {
        return plasmaProof || !GTFluids.is(fluid.getFluid(), "PLASMA");
    }

    boolean allowsGas(FluidStack fluid) {
        return gasProof || !GTFluids.isGas(fluid);
    }

    static long temperatureOf(FluidStack fluid) {
        return fluid.getFluidType().getTemperature(fluid);
    }
}
