package gregtech.machine.tank;

import net.neoforged.neoforge.fluids.FluidStack;

/** A small container that a tap above it fills, although no pipe can reach it. */
public interface TapFillable {
    /** @return how much of it went in */
    int pourIn(FluidStack added);
}
