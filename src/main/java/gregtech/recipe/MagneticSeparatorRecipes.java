package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialTags;
import gregtech.recipe.exported.ExportedRecipe;
import gregtech.recipe.exported.ExportedRecipes;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Pulls what is magnetic out of purified ores and sands. If the ore itself is magnetic, it is the other way round: the ore
 * sticks to the magnet, and what is not magnetic falls off.
 */
public final class MagneticSeparatorRecipes implements RecipeSource {
    private static final String MAP = "gt.recipe.magneticseparator";
    private static final Set<String> MAGNETIC = Set.of("PROPERTIES.MAGNETIC_PASSIVE", "PROPERTIES.MAGNETIC_ACTIVE");
    private static final long ENERGY_PER_TICK = 16;
    private static final long DURATION_PER_PIECE = 16;
    private static final int BYPRODUCTS = 5;
    private static final int BYPRODUCTS_PER_PIECE = 2;
    private static final int BYPRODUCT_CHANCE = 600;

    /** Only a few sands and dusts follow no rule. */
    public static final RecipeMap MAGNETIC_SEPARATOR = RecipeMap.of(MAP, List.of(
            ExportedRecipes.of(MAP, recipe -> recipe.inputs().stream().noneMatch(MagneticSeparatorRecipes::followsRule)),
            new MagneticSeparatorRecipes()));

    private MagneticSeparatorRecipes() {}

    private static boolean followsRule(ExportedRecipe.Stack input) {
        return input.prefix() != null && pieces(input.prefix()) > 0;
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
    public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
        ItemStack input = inputs.getFirst();
        return MaterialItemLookup.contentOf(input).filter(content -> pieces(content.form().name()) > 0 && isOre(content.material()))
                .flatMap(content -> separate(input, content));
    }

    private static boolean isOre(Material material) {
        return !material.hasTag(MaterialTags.ANTIMATTER) && !material.name().equals("Bedrock") && CleanedOre.exists("dust", material)
                && CleanedOre.exists("crushedPurified", material) && CleanedOre.exists("crushedPurifiedTiny", material);
    }

    /** Needs at least one byproduct that differs in this from the ore. If there are fewer than five, the rest is more of the ore. */
    private static Optional<MachineRecipe> separate(ItemStack input, Content ore) {
        Material material = ore.material();
        List<Material> byproducts = material.byproducts().stream().map(MaterialCatalog.get()::material)
                .filter(byproduct -> isMagnetic(byproduct) != isMagnetic(material)).toList();
        if (byproducts.isEmpty()) return Optional.empty();

        int pieces = pieces(ore.form().name());
        List<RecipeOutput> outputs = new ArrayList<>(List.of(RecipeOutput.certain(clean(material, pieces))));
        for (int i = 0; i < BYPRODUCTS; i++) {
            ItemStack output = CleanedOre.centrifugedTiny(i < byproducts.size() ? byproducts.get(i) : material, BYPRODUCTS_PER_PIECE * pieces);
            if (!output.isEmpty()) outputs.add(new RecipeOutput(output, BYPRODUCT_CHANCE));
        }
        return Optional.of(new MachineRecipe(List.of(input.copyWithCount(1)), outputs, List.of(), ENERGY_PER_TICK, DURATION_PER_PIECE * pieces));
    }

    private static ItemStack clean(Material material, int pieces) {
        if (pieces == 1) return CleanedOre.centrifugedTiny(material, 1);
        return MaterialItemLookup.stack(CleanedOre.exists("crushedCentrifuged", material) ? "crushedCentrifuged" : "dust", material, 1);
    }

    private static boolean isMagnetic(Material material) {
        return MAGNETIC.stream().anyMatch(material::hasTag);
    }
}
