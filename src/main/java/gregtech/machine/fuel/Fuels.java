package gregtech.machine.fuel;

import gregtech.machine.multiblock.process.FluidAmount;
import gregtech.machine.multiblock.process.FluidFuel;
import gregtech.recipe.FuelMap;
import net.minecraft.world.level.material.Fluid;

import java.util.HashMap;
import java.util.Map;

/** A {@link FuelMap} in the form that the arithmetic of generators asks for. It finds a fuel however little there is. */
public final class Fuels implements FluidFuel.Lookup<Fluid> {
    public static final Fuels BURN = new Fuels(FuelMap.BURN);
    public static final Fuels HOT = new Fuels(FuelMap.HOT);
    public static final Fuels ENGINE = new Fuels(FuelMap.ENGINE);

    private final FuelMap map;
    private volatile Map<Fluid, FluidFuel<Fluid>> fuels;

    private Fuels(FuelMap map) {
        this.map = map;
    }

    public FuelMap map() {
        return map;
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
            all.put(fuel.input().getFluid(), new FluidFuel<>(fuel.input().getAmount(), fuel.energy(), fuel.outputs().stream()
                    .map(output -> new FluidAmount<>(output.getFluid(), output.getAmount())).toList()));
        }
        return Map.copyOf(all);
    }
}
