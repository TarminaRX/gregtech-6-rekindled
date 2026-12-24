package gregtech.pipe;

import gregtech.fluid.FluidDefinition;
import gregtech.registry.GTFluids;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A fluid without an amount, together with everything a pipe has to know about it.
 *
 * <p>Pipes ask for that every tick, so it is only worked out once.
 */
public final class FluidKind {
    /** Those that the original knows and that have no extra data, which is nearly all. */
    private static final Map<Fluid, FluidKind> KNOWN = new ConcurrentHashMap<>();

    private final FluidStack sample;
    private final long temperature;
    private final boolean gas;
    private final boolean acid;
    private final boolean plasma;
    private final boolean magic;
    private final boolean water;

    private FluidKind(FluidStack stack) {
        sample = stack.copyWithAmount(1);
        temperature = stack.getFluidType().getTemperature(stack);
        gas = isGas(stack);
        acid = GTFluids.is(stack.getFluid(), "ACID");
        plasma = GTFluids.is(stack.getFluid(), "PLASMA");
        magic = GTFluids.is(stack.getFluid(), "MAGIC");
        water = GTFluids.is(stack.getFluid(), "WATER");
    }

    /** @param stack must not be empty */
    static FluidKind of(FluidStack stack) {
        boolean isPlain = stack.isComponentsPatchEmpty();
        FluidKind known = isPlain ? KNOWN.get(stack.getFluid()) : null;
        if (known != null) return known;
        FluidKind kind = new FluidKind(stack);
        if (isPlain && GTFluids.definitionOf(stack.getFluid()).isPresent()) {
            KNOWN.put(stack.getFluid(), kind);
        }
        return kind;
    }

    private static boolean isGas(FluidStack stack) {
        Optional<FluidDefinition> definition = GTFluids.definitionOf(stack.getFluid());
        if (definition.isEmpty()) return stack.is(Tags.Fluids.GASEOUS);
        return !definition.get().is("LIQUID") && (definition.get().gaseous() || definition.get().is("GAS"));
    }

    /** An amount of it. Fluid stacks cannot hold more than an {@code int}, so larger amounts are cut off there. */
    FluidStack toStack(long amount) {
        return sample.copyWithAmount((int) Math.min(amount, Integer.MAX_VALUE));
    }

    /** In Kelvin. */
    long temperature() {
        return temperature;
    }

    boolean isGas() {
        return gas;
    }

    boolean isAcid() {
        return acid;
    }

    boolean isPlasma() {
        return plasma;
    }

    boolean isMagic() {
        return magic;
    }

    /** Water of any kind, such as distilled water. */
    boolean isWater() {
        return water;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof FluidKind kind && FluidStack.isSameFluidSameComponents(sample, kind.sample);
    }

    @Override
    public int hashCode() {
        return FluidStack.hashFluidAndComponents(sample);
    }
}
