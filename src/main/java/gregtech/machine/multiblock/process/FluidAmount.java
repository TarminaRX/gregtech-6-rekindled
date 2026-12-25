package gregtech.machine.multiblock.process;

/** An amount of a fluid in litres. {@code F} is whatever stands for a kind of fluid, and is compared with {@code equals}. */
public record FluidAmount<F>(F fluid, long amount) {}
