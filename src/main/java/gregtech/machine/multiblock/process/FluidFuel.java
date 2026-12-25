package gregtech.machine.multiblock.process;

import java.util.List;

/**
 * What burning or cooling down a fluid gives.
 *
 * @param litres  how much of it is used at once
 * @param energy  the heat of that much, in the original the power of the recipe times its duration
 * @param exhaust what is left of that much, in the order of the original's recipe
 */
public record FluidFuel<F>(long litres, long energy, List<FluidAmount<F>> exhaust) {
    /** The fuels of one kind of machine: "gt.recipe.fuels.gas" for gas turbines, "gt.recipe.fuels.hot" for heat exchangers. */
    public interface Lookup<F> {
        /** @return the fuel, however little there is of it, or null if this is none */
        FluidFuel<F> find(F fluid);
    }

    public FluidFuel {
        if (litres <= 0 || energy <= 0) throw new IllegalArgumentException("A fuel needs an amount and energy");
        exhaust = List.copyOf(exhaust);
    }
}
