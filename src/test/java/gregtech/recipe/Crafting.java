package gregtech.recipe;

import gregtech.TestLevels;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;

/** Uses the crafting recipes of a test server. */
public final class Crafting {
    /** Recipes by their position in the game's list. */
    private static final Map<Item, Map<Integer, CraftingRecipe>> BY_INGREDIENT = new HashMap<>();
    private static final Map<Integer, CraftingRecipe> FOR_ANYTHING = new HashMap<>();
    private static RecipeManager indexed;

    private Crafting() {}

    /** The result of a crafting grid, or an empty stack if nothing matches. */
    public static ItemStack craft(MinecraftServer server, int width, int height, ItemStack... grid) {
        CraftingInput input = CraftingInput.ofPositioned(width, height, Arrays.asList(grid)).input();
        Level level = TestLevels.overworld(server);
        Item first = input.items().stream().filter(stack -> !stack.isEmpty()).findFirst().orElseThrow().getItem();
        return candidates(server.getRecipeManager(), first).stream()
                .filter(recipe -> recipe.matches(input, level)).findFirst()
                .map(recipe -> recipe.assemble(input, server.registryAccess()))
                .orElse(ItemStack.EMPTY);
    }

    /**
     * All recipes that could use an item, in the order in which the game tries them. Trying all of them takes the tests
     * longer than everything else.
     */
    private static synchronized List<CraftingRecipe> candidates(RecipeManager manager, Item item) {
        if (indexed != manager) {
            indexed = manager;
            BY_INGREDIENT.clear();
            FOR_ANYTHING.clear();
            List<RecipeHolder<CraftingRecipe>> all = manager.getAllRecipesFor(RecipeType.CRAFTING);
            for (int position = 0; position < all.size(); position++) index(all.get(position).value(), position);
        }
        SortedMap<Integer, CraftingRecipe> candidates = new TreeMap<>(FOR_ANYTHING);
        candidates.putAll(BY_INGREDIENT.getOrDefault(item, Map.of()));
        return List.copyOf(candidates.values());
    }

    private static void index(CraftingRecipe recipe, int position) {
        if (recipe.isSpecial() || recipe.getIngredients().isEmpty()) FOR_ANYTHING.put(position, recipe);
        for (Ingredient ingredient : recipe.getIngredients()) {
            for (ItemStack stack : ingredient.getItems()) {
                BY_INGREDIENT.computeIfAbsent(stack.getItem(), key -> new HashMap<>()).put(position, recipe);
            }
        }
    }
}
