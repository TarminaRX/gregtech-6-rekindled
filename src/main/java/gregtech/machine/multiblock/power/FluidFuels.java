package gregtech.machine.multiblock.power;

import gregtech.machine.multiblock.process.FluidAmount;
import gregtech.machine.multiblock.process.FluidFuel;
import gregtech.recipe.FuelMap;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.HashMap;
import java.util.Map;

/** A {@link FuelMap} in the form that the arithmetic of large machines asks for. It finds a fuel however little there is. */
final class FluidFuels implements FluidFuel.Lookup<Fluid> {
    static final FluidFuels GAS = new FluidFuels(FuelMap.GAS);
    static final FluidFuels HOT = new FluidFuels(FuelMap.HOT);

    private final FuelMap map;
    private Map<Fluid, FluidFuel<Fluid>> fuels;

    private FluidFuels(FuelMap map) {
        this.map = map;
    }

    @Override
    public FluidFuel<Fluid> find(Fluid fluid) {
        Map<Fluid, FluidFuel<Fluid>> known = fuels;
        if (known == null) fuels = known = read();
        return known.get(fluid);
    }

    private Map<Fluid, FluidFuel<Fluid>> read() {
        Map<Fluid, FluidFuel<Fluid>> all = new HashMap<>();
        for (FuelMap.Fuel fuel : map.fuels()) {
            all.put(fuel.input().getFluid(), new FluidFuel<>(fuel.input().getAmount(), fuel.energy(),
                    fuel.outputs().stream().map(FluidFuels::amountOf).toList()));
        }
        return Map.copyOf(all);
    }

    private static FluidAmount<Fluid> amountOf(FluidStack stack) {
        return new FluidAmount<>(stack.getFluid(), stack.getAmount());
    }
}
