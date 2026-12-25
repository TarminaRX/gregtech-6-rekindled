package gregtech.recipe;

import gregtech.fluid.MaterialFluids;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.material.MatterState;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** Splits large molecules with steam. With molten wax it also washes what is left of the byproducts out of refined ore. */
public final class SteamCrackerRecipes implements FluidRecipeSource {
    private static final long ENERGY_PER_TICK = 16;
    private static final int STEAM_PER_WATER = 160;
    private static final long DURATION_PER_PIECE = 16;
    private static final int BYPRODUCT_CHANCE = 4000;
    private static final int BYPRODUCTS = 2;
    private static final long ROOM_TEMPERATURE = 293;
    /** Every kind of wax that melts. */
    private static final List<String> WAXES = List.of("Wax", "WaxAmnesic", "WaxBee", "WaxMagic", "WaxParaffin", "WaxPlant",
            "WaxRefractory", "WaxSoulful");

    public static final RecipeMap STEAM_CRACKER = RecipeMap.of("gt.recipe.steamcracking",
            List.of(new LazyRecipes(SteamCrackerRecipes::gases), new SteamCrackerRecipes()));

    private SteamCrackerRecipes() {}

    private static List<MachineRecipe> gases() {
        return List.of(
                cracking("propane", fluid("hydrogen", 2), fluid("methane", 27), fluid("ethylene", 42), fluid("propylene", 19)),
                cracking("butane", fluid("hydrogen", 5), fluid("methane", 9), fluid("ethylene", 78), fluid("propylene", 3)));
    }

    private static MachineRecipe cracking(String gas, FluidStack... results) {
        return new MachineRecipe(List.of(), List.of(), List.of(fluid("steam", 1000), fluid(gas, 100)), List.of(results),
                ENERGY_PER_TICK, 64);
    }

    private static FluidStack fluid(String name, int amount) {
        return new FluidStack(GTFluids.get(name), amount);
    }

    @Override
    public Optional<MachineRecipe> find(Level level, MachineInputs inputs) {
        for (ItemStack input : inputs.items()) {
            Optional<Content> ore = MaterialItemLookup.contentOf(input).filter(SteamCrackerRecipes::isRefinedOre);
            if (ore.isPresent()) return wax(inputs).map(wax -> wash(input, ore.get(), wax)).filter(recipe -> hasFluids(inputs, recipe));
        }
        return Optional.empty();
    }

    @Override
    public boolean accepts(Level level, ItemStack input) {
        return MaterialItemLookup.contentOf(input).filter(SteamCrackerRecipes::isRefinedOre).isPresent();
    }

    @Override
    public boolean accepts(Level level, FluidStack input) {
        return input.is(GTFluids.get("steam")) || waxOf(input).isPresent();
    }

    private static boolean isRefinedOre(Content content) {
        return pieces(content.form()) > 0 && !content.material().hasTag(MaterialTags.ANTIMATTER)
                && !content.material().name().equals("Bedrock")
                // The original wants both sizes to exist.
                && Stream.of("crushedCentrifuged", "crushedCentrifugedTiny")
                        .noneMatch(form -> MaterialItemLookup.stack(form, content.material(), 1).isEmpty());
    }

    /** How many tiny pieces of ore an item is worth, or 0 if it is something else. */
    private static int pieces(MaterialForm form) {
        return switch (form.name()) {
            case "crushedCentrifuged" -> 9;
            case "crushedCentrifugedTiny" -> 1;
            default -> 0;
        };
    }

    private static Optional<Material> wax(MachineInputs inputs) {
        return inputs.fluids().stream().flatMap(fluid -> waxOf(fluid).stream()).findFirst();
    }

    private static Optional<Material> waxOf(FluidStack fluid) {
        return fluid.isEmpty() ? Optional.empty() : MaterialFluids.contentsOfBucket(fluid.getFluid())
                .filter(contents -> WAXES.contains(contents.material()))
                .map(contents -> MaterialCatalog.get().material(contents.material()));
    }

    private static boolean hasFluids(MachineInputs inputs, MachineRecipe recipe) {
        return recipe.fluidInputs().stream().allMatch(needed -> inputs.fluids().stream().anyMatch(present ->
                present.is(needed.getFluid()) && present.getAmount() >= needed.getAmount()));
    }

    private static MachineRecipe wash(ItemStack input, Content ore, Material wax) {
        int pieces = pieces(ore.form());
        List<RecipeOutput> dusts = new ArrayList<>(List.of(RecipeOutput.certain(dust(ore.material(), pieces))));
        List<FluidStack> fluids = new ArrayList<>(List.of(new FluidStack(Fluids.WATER, pieces)));
        for (int i = 0; i < BYPRODUCTS; i++) {
            Material byproduct = i < ore.material().byproducts().size()
                    ? MaterialCatalog.get().material(ore.material().byproducts().get(i)) : ore.material();
            FluidStack fluid = atRoomTemperature(byproduct, MaterialUnits.UNIT / 18);
            if (!fluid.isEmpty()) {
                fluids.add(fluid.copyWithAmount(fluid.getAmount() * pieces));
                continue;
            }
            ItemStack dust = dust(byproduct, pieces);
            if (!dust.isEmpty()) dusts.add(new RecipeOutput(dust, BYPRODUCT_CHANCE));
        }
        return new MachineRecipe(List.of(RecipeInput.used(input.copyWithCount(1))), dusts,
                List.of(fluid("steam", STEAM_PER_WATER * pieces),
                        MaterialFluids.stack(wax, MatterState.LIQUID, MaterialUnits.UNIT * pieces / 9, Rounding.UP)),
                fluids, ENERGY_PER_TICK, DURATION_PER_PIECE * pieces);
    }

    private static ItemStack dust(Material material, int count) {
        return MaterialItemLookup.stack("dustTiny", material, count);
    }

    /** What an amount of a byproduct runs off as, or an empty stack if it is solid. */
    static FluidStack atRoomTemperature(Material material, long amount) {
        MatterState state = ROOM_TEMPERATURE >= material.plasmaPoint() ? MatterState.PLASMA
                : ROOM_TEMPERATURE >= material.boilingPoint() ? MatterState.GAS
                : ROOM_TEMPERATURE >= material.meltingPoint() ? MatterState.LIQUID : MatterState.SOLID;
        return MaterialFluids.stack(material, state, amount, Rounding.UP);
    }

    /** Every refined ore with every wax, and plenty of steam. */
    @Override
    public Stream<MachineRecipe> examples(Level level) {
        List<FluidStack> waxes = RecipeExamples.allFluids().filter(fluid -> waxOf(fluid).isPresent()).toList();
        FluidStack steam = RecipeExamples.fullTank(GTFluids.get("steam"));
        return RecipeExamples.allItems().filter(item -> accepts(level, item)).flatMap(ore -> waxes.stream()
                .flatMap(wax -> find(level, new MachineInputs(List.of(ore), List.of(steam, wax))).stream()));
    }
}
