package gregtech.integration.jei;

import gregtech.GregTech;
import gregtech.recipe.pieces.PieceRules;
import gregtech.recipe.viewer.PieceCrafting;
import gregtech.recipe.viewer.ToolAssemblyExamples;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.advanced.ISimpleRecipeManagerPlugin;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.item.crafting.ShapelessRecipe;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Crafting recipes that the game only knows as one rule each, made for the item somebody looks at: joining and splitting
 * pieces, and tool heads on rods.
 */
final class CraftingLookup implements ISimpleRecipeManagerPlugin<RecipeHolder<CraftingRecipe>> {
    private static final int GRID = 3;

    @Override
    public boolean isHandledInput(ITypedIngredient<?> ingredient) {
        return !getRecipesForInput(ingredient).isEmpty();
    }

    @Override
    public boolean isHandledOutput(ITypedIngredient<?> ingredient) {
        return !getRecipesForOutput(ingredient).isEmpty();
    }

    @Override
    public List<RecipeHolder<CraftingRecipe>> getRecipesForInput(ITypedIngredient<?> ingredient) {
        Optional<ItemStack> stack = ingredient.getItemStack();
        if (stack.isEmpty()) return List.of();
        List<RecipeHolder<CraftingRecipe>> recipes = new ArrayList<>();
        PieceCrafting.using(stack.get()).forEach(example -> recipes.add(recipeOf(example)));
        ToolAssemblyExamples.using(stack.get()).forEach(example -> recipes.add(recipeOf(example)));
        return recipes;
    }

    @Override
    public List<RecipeHolder<CraftingRecipe>> getRecipesForOutput(ITypedIngredient<?> ingredient) {
        Optional<ItemStack> stack = ingredient.getItemStack();
        if (stack.isEmpty()) return List.of();
        List<RecipeHolder<CraftingRecipe>> recipes = new ArrayList<>();
        PieceCrafting.producing(stack.get()).forEach(example -> recipes.add(recipeOf(example)));
        ToolAssemblyExamples.producing(stack.get()).forEach(example -> recipes.add(recipeOf(example)));
        return recipes;
    }

    /** Tens of thousands; they are only shown for an item. */
    @Override
    public List<RecipeHolder<CraftingRecipe>> getAllRecipes() {
        return List.of();
    }

    /** Shapeless, or with the piece behind as many empty slots as the rule wants. */
    static RecipeHolder<CraftingRecipe> recipeOf(PieceRules.Example example) {
        ItemStack piece = example.input().copyWithCount(1);
        ResourceLocation id = GregTech.id("pieces/" + pathOf(piece) + "/" + example.input().getCount() + "/" + example.slotsBefore());
        if (example.slotsBefore() == 0) {
            NonNullList<Ingredient> ingredients = NonNullList.create();
            for (int i = 0; i < example.input().getCount(); i++) ingredients.add(Ingredient.of(piece));
            return new RecipeHolder<>(id, new ShapelessRecipe("", CraftingBookCategory.MISC, example.output(), ingredients));
        }
        int height = example.slotsBefore() / GRID + 1;
        NonNullList<Ingredient> grid = NonNullList.withSize(GRID * height, Ingredient.EMPTY);
        grid.set(example.slotsBefore(), Ingredient.of(piece));
        return new RecipeHolder<>(id, new ShapedRecipe("", CraftingBookCategory.MISC,
                new ShapedRecipePattern(GRID, height, grid, Optional.empty()), example.output()));
    }

    static RecipeHolder<CraftingRecipe> recipeOf(ToolAssemblyExamples.Example example) {
        ResourceLocation id = GregTech.id("tool_assembly/" + pathOf(example.head()));
        NonNullList<Ingredient> ingredients = NonNullList.of(Ingredient.EMPTY, Ingredient.of(example.head()), Ingredient.of(example.rods()));
        return new RecipeHolder<>(id, new ShapelessRecipe("", CraftingBookCategory.EQUIPMENT, example.tool(), ingredients));
    }

    private static String pathOf(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
    }
}
