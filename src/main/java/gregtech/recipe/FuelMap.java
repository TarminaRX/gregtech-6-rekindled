package gregtech.recipe;

import com.google.common.base.Supplier;
import com.google.common.base.Suppliers;
import gregtech.recipe.exported.ExportedRecipes;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Fluids that a generator turns into energy.
 *
 * <p>Another kind of generator needs one line here and its file in build.gradle. Fluidized beds also take items, so they
 * have a {@link RecipeMap} instead, see {@link FluidizedBedFuels}.
 */
public final class FuelMap {
    /**
     * One thing to burn or to cool down.
     *
     * @param input    the smallest amount that can be used at once. The original always uses multiples of it
     * @param outputs  what is left of that amount
     * @param power    energy per tick in the original. A generator that takes smaller packets than this cannot use the fuel
     * @param duration ticks in the original. Only its product with the power matters for how much energy there is
     */
    public record Fuel(FluidStack input, List<FluidStack> outputs, long power, long duration) {
        /** What the {@link #input} gives, before losses. */
        public long energy() {
            return power * duration;
        }

        /** How often a tank has enough for the {@link #input}. */
        public int uses(int amount) {
            return amount / input.getAmount();
        }
    }

    /** For large heat exchangers. */
    public static final FuelMap HOT = new FuelMap("gt.recipe.fuels.hot");
    /** For large gas turbines. */
    public static final FuelMap GAS = new FuelMap("gt.recipe.fuels.gas");
    /** For burning boxes, both those for liquids and those for gas. */
    public static final FuelMap BURN = new FuelMap("gt.recipe.fuels.burn");
    /** For diesel engines. */
    public static final FuelMap ENGINE = new FuelMap("gt.recipe.fuels.engine");

    private static final List<FuelMap> ALL = List.of(HOT, GAS, BURN, ENGINE);

    private final String name;
    private final Supplier<Map<Fluid, Fuel>> fuels;

    private FuelMap(String name) {
        this.name = name;
        fuels = Suppliers.memoize(() -> read(name));
    }

    private static Map<Fluid, Fuel> read(String name) {
        Map<Fluid, Fuel> fuels = new HashMap<>();
        for (MachineRecipe recipe : ExportedRecipes.of(name).recipes()) {
            FluidStack input = recipe.fluidInputs().getFirst();
            boolean isFuel = recipe.inputs().isEmpty() && recipe.outputs().isEmpty() && recipe.fluidInputs().size() == 1 && recipe.energyPerTick() < 0;
            if (!isFuel) throw new IllegalStateException("Not a fluid that gives energy: " + recipe);
            // Energy that comes out is negative in the original.
            Fuel fuel = new Fuel(input, recipe.fluidOutputs(), -recipe.energyPerTick(), recipe.duration());
            if (fuels.put(input.getFluid(), fuel) != null) throw new IllegalStateException("Two fuels of " + input);
        }
        return Map.copyOf(fuels);
    }

    public static List<FuelMap> all() {
        return ALL;
    }

    /** Full name in the original, such as {@code gt.recipe.fuels.hot}. */
    public String name() {
        return name;
    }

    /** The fuels as the original's recipes, which give energy instead of taking it. */
    public Stream<MachineRecipe> examples() {
        return fuels.get().values().stream().map(fuel -> new MachineRecipe(List.of(), List.of(), List.of(fuel.input()),
                fuel.outputs(), -fuel.power(), fuel.duration()));
    }

    /** What the original calls it, such as "Hot Fuels". */
    public String displayName() {
        return RecipeMapSettings.of(name).displayName();
    }

    /** Has to be called once at startup, so that mistakes stop the game right away. */
    public void prepare() {
        fuels.get();
    }

    /** What a fluid gives, no matter how much of it there is. */
    public Optional<Fuel> find(FluidStack fluid) {
        return Optional.ofNullable(fuels.get().get(fluid.getFluid()));
    }

    public boolean accepts(FluidStack fluid) {
        return find(fluid).isPresent();
    }

    /** All of them, in no particular order. */
    public List<Fuel> fuels() {
        return List.copyOf(fuels.get().values());
    }
}
