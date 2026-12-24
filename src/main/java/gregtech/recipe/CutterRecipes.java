package gregtech.recipe;

import gregtech.material.Material;
import gregtech.recipe.FormRecipe.OutputMaterial;
import gregtech.recipe.exported.ExportedRecipes;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import static gregtech.recipe.FormRecipe.Portion.of;

/** What a buzzsaw does: it cuts big things into smaller ones while a fluid cools the blade. */
public final class CutterRecipes implements FluidRecipeSource {
    private static final String MAP = "gt.recipe.cutter";
    /** Ticks for a single cut with the best coolant, and also the litres it takes. */
    private static final long PER_CUT = 16;
    private static final long METAL_ENERGY_PER_TICK = 32;
    private static final long GEM_ENERGY_PER_TICK = 96;

    /** @param cost how many times as long everything takes with it, and how many times as much of it is needed */
    private record Coolant(String fluid, int cost) {}

    /** The wood in the fixed recipes can also be cut with mineral water. */
    private static final List<Coolant> COOLANTS = List.of(new Coolant("water", 4), new Coolant("spectral_dew", 4),
            new Coolant("ic2distilledwater", 3), new Coolant("lubricant", 1));

    /** Without a coolant, and with the time that the best one takes. */
    private static final RecipeSource CUTS = new LeftoverDust(new FormRecipes(List.of(
            cut("blockSolid", "plate", 8, 7, METAL_ENERGY_PER_TICK),
            cut("stickLong", "stick", 2, 1, METAL_ENERGY_PER_TICK),
            cut("stick", "bolt", 4, 3, METAL_ENERGY_PER_TICK),
            cut("plate", "plateTiny", 8, 4, METAL_ENERGY_PER_TICK),
            cut("plateGem", "plateGemTiny", 8, 4, METAL_ENERGY_PER_TICK),
            cut("gemChipped", "plateGemTiny", 2, 1, METAL_ENERGY_PER_TICK),
            cut("gemFlawed", "plateGemTiny", 4, 2, METAL_ENERGY_PER_TICK),
            cut("gem", "plateGem", 1, 1, GEM_ENERGY_PER_TICK),
            cut("gemFlawless", "plateGem", 2, 1, GEM_ENERGY_PER_TICK),
            cut("gemExquisite", "plateGem", 4, 3, GEM_ENERGY_PER_TICK),
            cut("gemLegendary", "plateGem", 8, 7, GEM_ENERGY_PER_TICK),
            cut("bouleGt", "plateGem", 4, 3, METAL_ENERGY_PER_TICK),
            cut("ingotDouble", "ingot", 2, 1, METAL_ENERGY_PER_TICK),
            cut("ingotTriple", "ingot", 3, 2, METAL_ENERGY_PER_TICK),
            cut("ingotQuadruple", "ingot", 4, 3, METAL_ENERGY_PER_TICK),
            cut("ingotQuintuple", "ingot", 5, 4, METAL_ENERGY_PER_TICK),
            cut("plateDouble", "plate", 2, 1, METAL_ENERGY_PER_TICK),
            cut("plateTriple", "plate", 3, 2, METAL_ENERGY_PER_TICK),
            cut("plateQuadruple", "plate", 4, 3, METAL_ENERGY_PER_TICK),
            cut("plateQuintuple", "plate", 5, 4, METAL_ENERGY_PER_TICK),
            // The original registers glass panes under both names.
            cut("plate", "plateGemTiny", 8, 4, METAL_ENERGY_PER_TICK, material -> material.name().equals("Glass")))), RecipeOutput.CERTAIN);

    /** The original asks the fixed recipes first. */
    public static final RecipeMap CUTTER = RecipeMap.of(MAP, List.of(ExportedRecipes.of(MAP), new CutterRecipes()));

    private CutterRecipes() {}

    private static FormRecipe cut(String input, String output, int count, int cuts, long energyPerTick) {
        return cut(input, output, count, cuts, energyPerTick, FormingRules.SOLID);
    }

    private static FormRecipe cut(String input, String output, int count, int cuts, long energyPerTick, Predicate<Material> condition) {
        return new FormRecipe(List.of(of(input, 1)), List.of(of(output, count).certain()), OutputMaterial.SAME,
                energyPerTick, material -> cuts * PER_CUT, condition);
    }

    @Override
    public Optional<MachineRecipe> find(Level level, MachineInputs inputs) {
        Optional<MachineRecipe> cut = CUTS.find(level, inputs.items());
        if (cut.isEmpty()) return Optional.empty();
        for (Coolant coolant : COOLANTS) {
            for (FluidStack fluid : inputs.fluids()) {
                if (!fluid.is(GTFluids.get(coolant.fluid))) continue;
                MachineRecipe recipe = cooled(cut.get(), coolant);
                if (fluid.getAmount() >= recipe.fluidInputs().getFirst().getAmount()) return Optional.of(recipe);
            }
        }
        return Optional.empty();
    }

    /** Better materials heat up the blade more, but take no longer. */
    private static MachineRecipe cooled(MachineRecipe cut, Coolant coolant) {
        int quality = MaterialItemLookup.contentOf(cut.inputs().getFirst().item()).orElseThrow().material().toolQuality();
        long duration = cut.duration() * coolant.cost;
        FluidStack needed = new FluidStack(GTFluids.get(coolant.fluid), Math.toIntExact(duration * (1 + quality)));
        return new MachineRecipe(cut.inputs(), cut.outputs(), List.of(needed), List.of(), cut.energyPerTick(), duration);
    }

    @Override
    public boolean accepts(Level level, ItemStack input) {
        return CUTS.accepts(level, input);
    }

    @Override
    public boolean accepts(Level level, FluidStack input) {
        return COOLANTS.stream().anyMatch(coolant -> input.is(GTFluids.get(coolant.fluid)));
    }
}
