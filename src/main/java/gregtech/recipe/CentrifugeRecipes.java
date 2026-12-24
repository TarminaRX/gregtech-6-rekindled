package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import gregtech.recipe.exported.ExportedRecipe;
import gregtech.recipe.exported.ExportedRecipes;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** What a centrifuge does: it spins three byproducts out of every purified ore, and separates mixtures. */
public final class CentrifugeRecipes implements CandidateSource {
    private static final String MAP = "gt.recipe.centrifuge";
    private static final long ENERGY_PER_TICK = 16;
    private static final long DURATION_PER_PIECE = 16;
    private static final int BYPRODUCTS = 3;
    private static final int BYPRODUCT_CHANCE = 1000;
    private static final long FLUID_PER_PIECE = MaterialUnits.UNIT / 72;

    public static final RecipeMap CENTRIFUGE = RecipeMap.of(MAP, List.of(new ClashingRecipes(
            ExportedRecipes.of(MAP, recipe -> recipe.inputs().stream().noneMatch(CentrifugeRecipes::followsRule)),
            new CentrifugeRecipes(), new OilSandRecipes())));

    private CentrifugeRecipes() {}

    private static boolean followsRule(ExportedRecipe.Stack input) {
        return input.prefix() != null && (pieces(input.prefix()) > 0 || OilSandRecipes.isOilSand(input.prefix(), input.material()));
    }

    /** How many tiny pieces a form is worth, or 0 if it is not purified ore. */
    private static int pieces(String form) {
        return switch (form) {
            case "crushedPurified" -> CleanedOre.TINY_PIECES;
            case "crushedPurifiedTiny" -> 1;
            default -> 0;
        };
    }

    @Override
    public List<MachineRecipe> candidates(MachineInputs inputs) {
        return inputs.items().stream().flatMap(item -> oreIn(item).map(ore -> spin(item, ore)).stream()).toList();
    }

    private static Optional<Content> oreIn(ItemStack input) {
        return MaterialItemLookup.contentOf(input).filter(content -> pieces(content.form().name()) > 0
                && !content.material().hasTag(MaterialTags.ANTIMATTER) && !content.material().name().equals("Bedrock")
                && CleanedOre.exists("dust", content.material()) && CleanedOre.exists("crushedPurified", content.material())
                && CleanedOre.exists("crushedPurifiedTiny", content.material()));
    }

    /** If the ore has fewer than three byproducts, there is a chance for more of the ore itself. */
    private static MachineRecipe spin(ItemStack input, Content ore) {
        Material material = ore.material();
        int pieces = pieces(ore.form().name());
        List<RecipeOutput> outputs = new ArrayList<>(List.of(RecipeOutput.certain(CleanedOre.centrifugedTiny(material, pieces))));
        List<FluidStack> fluids = new ArrayList<>();
        for (int i = 0; i < BYPRODUCTS; i++) {
            Material byproduct = i < material.byproducts().size() ? MaterialCatalog.get().material(material.byproducts().get(i)) : material;
            FluidStack fluid = SteamCrackerRecipes.atRoomTemperature(byproduct, FLUID_PER_PIECE);
            ItemStack solid = CleanedOre.centrifugedTiny(byproduct, pieces);
            if (!fluid.isEmpty()) fluids.add(fluid.copyWithAmount(fluid.getAmount() * pieces));
            else if (!solid.isEmpty()) outputs.add(new RecipeOutput(solid, BYPRODUCT_CHANCE));
        }
        return new MachineRecipe(List.of(RecipeInput.used(input.copyWithCount(1))), outputs, List.of(), fluids,
                ENERGY_PER_TICK, DURATION_PER_PIECE * pieces * (1 + material.toolQuality()));
    }

    @Override
    public boolean accepts(ItemStack input) {
        return oreIn(input).isPresent();
    }

    @Override
    public boolean accepts(FluidStack input) {
        return false;
    }
}
