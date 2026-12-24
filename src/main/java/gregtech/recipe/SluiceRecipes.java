package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialTags;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Washes crushed ore. With water that can bring out all of its byproducts, and with petrotheum twice as much of the ore itself. */
public final class SluiceRecipes implements FluidRecipeSource {
    private static final long ENERGY_PER_TICK = 16;
    private static final long DURATION_PER_PIECE = 16;
    private static final int WATER_PER_PIECE = 100;
    private static final int PETROTHEUM_PER_PIECE = 5;
    private static final int BYPRODUCTS = 8;
    private static final int BYPRODUCT_CHANCE = 300;

    public static final RecipeMap SLUICE = RecipeMap.of("gt.recipe.sluice", List.of(new SluiceRecipes()));

    private SluiceRecipes() {}

    @Override
    public Optional<MachineRecipe> find(Level level, MachineInputs inputs) {
        ItemStack ore = inputs.items().getFirst();
        FluidStack fluid = inputs.fluids().isEmpty() ? FluidStack.EMPTY : inputs.fluids().getFirst();
        if (!accepts(level, fluid)) return Optional.empty();
        boolean isWater = Waters.contain(fluid);
        return MaterialItemLookup.contentOf(ore).filter(SluiceRecipes::isCrushedOre)
                .filter(content -> isWater ? canWash(content.material()) : canDissolve(content.material(), pieces(content)))
                .map(content -> isWater ? wash(ore, content, fluid) : dissolve(ore, content))
                .filter(inputs::areEnoughFor);
    }

    private static boolean isCrushedOre(Content content) {
        return pieces(content) > 0 && !content.material().hasTag(MaterialTags.ANTIMATTER);
    }

    /** How many tiny pieces of crushed ore it is, or 0 if it is something else. */
    private static int pieces(Content content) {
        return switch (content.form().name()) {
            case "crushed" -> CleanedOre.TINY_PIECES;
            case "crushedTiny" -> 1;
            default -> 0;
        };
    }

    private static boolean canWash(Material material) {
        return !material.name().equals("Bedrock") && CleanedOre.exists("dust", material)
                && CleanedOre.exists("crushed", material) && CleanedOre.exists("crushedTiny", material);
    }

    private static boolean canDissolve(Material material, int pieces) {
        return !material.hasTag(MaterialTags.INVALID) && CleanedOre.exists("crushedPurifiedTiny", material)
                && (pieces == 1 || CleanedOre.exists("crushedPurified", material));
    }

    /** Each of eight byproducts has a small chance. If the ore has fewer, the rest is more of the ore itself. */
    private static MachineRecipe wash(ItemStack ore, Content content, FluidStack water) {
        Material material = content.material();
        int pieces = pieces(content);
        List<RecipeOutput> outputs = new ArrayList<>(List.of(RecipeOutput.certain(clean(material, pieces, 1))));
        for (int i = 0; i < BYPRODUCTS; i++) {
            Material byproduct = i < material.byproducts().size() ? MaterialCatalog.get().material(material.byproducts().get(i)) : material;
            ItemStack output = CleanedOre.purifiedTiny(byproduct, pieces);
            if (!output.isEmpty()) outputs.add(new RecipeOutput(output, BYPRODUCT_CHANCE));
        }
        return new MachineRecipe(List.of(RecipeInput.used(ore.copyWithCount(1))), outputs,
                List.of(water.copyWithAmount(WATER_PER_PIECE * pieces)),
                List.of(new FluidStack(GTFluids.get("sluicejuice"), WATER_PER_PIECE * pieces)), ENERGY_PER_TICK, DURATION_PER_PIECE * pieces);
    }

    private static MachineRecipe dissolve(ItemStack ore, Content content) {
        Material material = content.material();
        int pieces = pieces(content);
        ItemStack sand = MaterialItemLookup.stack(pieces == 1 ? "dustTiny" : "dust", MaterialCatalog.get().material("SluiceSand"), 1);
        return new MachineRecipe(List.of(RecipeInput.used(ore.copyWithCount(1))),
                List.of(RecipeOutput.certain(clean(material, pieces, 2)),
                        new RecipeOutput(CleanedOre.purifiedTiny(material, pieces), RecipeOutput.CERTAIN / 2),
                        RecipeOutput.certain(sand)),
                List.of(new FluidStack(GTFluids.get("petrotheum"), PETROTHEUM_PER_PIECE * pieces)),
                List.of(), ENERGY_PER_TICK, DURATION_PER_PIECE * pieces);
    }

    private static ItemStack clean(Material material, int pieces, int count) {
        return pieces == 1 ? CleanedOre.purifiedTiny(material, count) : CleanedOre.purified(material, count);
    }

    @Override
    public boolean accepts(Level level, ItemStack input) {
        return MaterialItemLookup.contentOf(input).filter(SluiceRecipes::isCrushedOre)
                .filter(content -> canWash(content.material()) || canDissolve(content.material(), pieces(content))).isPresent();
    }

    @Override
    public boolean accepts(Level level, FluidStack input) {
        return Waters.contain(input) || input.is(GTFluids.get("petrotheum"));
    }
}
