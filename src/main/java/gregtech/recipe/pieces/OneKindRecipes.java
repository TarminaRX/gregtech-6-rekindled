package gregtech.recipe.pieces;

import com.google.common.collect.MapMaker;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The ordinary recipes that take nothing but one kind of material item, such as four bricks for a block of them. In the
 * original they come before the rules for pieces.
 *
 * @param byItem recipes by what they take
 */
record OneKindRecipes(Map<Item, List<CraftingRecipe>> byItem) {
    /** By the list of recipes in a {@link RecipeManager}, which is a new one after every reload. */
    private static final Map<Collection<RecipeHolder<?>>, OneKindRecipes> KNOWN = new MapMaker().weakKeys().makeMap();

    static OneKindRecipes of(RecipeManager manager) {
        return KNOWN.computeIfAbsent(manager.getRecipes(), recipes -> find(manager));
    }

    boolean anyMatches(CraftingInput input, Level level) {
        for (ItemStack stack : input.items()) {
            if (stack.isEmpty()) continue;
            for (CraftingRecipe recipe : byItem.getOrDefault(stack.getItem(), List.of())) if (recipe.matches(input, level)) return true;
            return false;
        }
        return false;
    }

    private static OneKindRecipes find(RecipeManager manager) {
        Map<Item, List<CraftingRecipe>> byItem = new HashMap<>();
        for (RecipeHolder<CraftingRecipe> holder : manager.getAllRecipesFor(RecipeType.CRAFTING)) {
            CraftingRecipe recipe = holder.value();
            List<Ingredient> ingredients = recipe.getIngredients().stream().filter(ingredient -> !ingredient.isEmpty()).toList();
            if (ingredients.isEmpty() || !ingredients.stream().allMatch(ingredients.getFirst()::equals)) continue;
            for (ItemStack stack : ingredients.getFirst().getItems()) {
                if (MaterialItemLookup.contentOf(stack).isEmpty()) continue;
                byItem.computeIfAbsent(stack.getItem(), item -> new ArrayList<>()).add(recipe);
            }
        }
        return new OneKindRecipes(Map.copyOf(byItem));
    }
}
