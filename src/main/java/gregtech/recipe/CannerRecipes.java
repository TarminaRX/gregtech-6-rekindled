package gregtech.recipe;

import gregtech.recipe.exported.ExportedRecipe;
import gregtech.recipe.exported.ExportedRecipes;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * What a canning machine does: it fills and empties containers. 2,343 of its 3,609 recipes are for glass tubes and 578
 * more for bottles, buckets and bowls, so those are rules. Drums and the like have no recipe in the original either.
 */
public final class CannerRecipes {
    private static final String MAP = "gt.recipe.canner";
    private static final Set<String> EMPTY_CONTAINERS = Set.of("minecraft:glass_bottle", "minecraft:bucket", "minecraft:bowl");

    public static final RecipeMap CANNER = RecipeMap.of(MAP, List.of(
            new CannerSource(ExportedRecipes.of(MAP, recipe -> !followsRule(recipe))),
            new UsedPowerCells()));

    private CannerRecipes() {}

    /** Whether {@link CannerTubes} or {@link CannerContainers} make it. */
    static boolean followsRule(ExportedRecipe recipe) {
        return Stream.concat(recipe.inputs().stream(), recipe.outputs().stream()).anyMatch(stack -> stack != null
                && (CannerTubes.FORM.equals(stack.prefix()) || EMPTY_CONTAINERS.contains(stack.item())));
    }
}
