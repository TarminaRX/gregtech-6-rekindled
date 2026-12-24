package gregtech.resource;

import com.google.gson.JsonParser;
import gregtech.GregTech;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class SmeltingRecipesTest {
    private static final int ORIGINAL_RECIPES = 1101;

    @Test
    void accountsForEveryRecipeOfTheOriginal(MinecraftServer server) {
        SmeltingRecipes.Summary summary = SmeltingRecipes.create().summary();
        assertEquals(ORIGINAL_RECIPES, summary.created() + summary.alreadyInMinecraft()
                + summary.duplicates() + summary.missingItems());
        assertTrue(summary.created() >= 715, summary.toString());
    }

    @Test
    void theGameLoadsAllOfThemWithoutConflicts(MinecraftServer server) {
        List<String> problems = new ArrayList<>();
        SmeltingRecipes.create().files().forEach((file, text) -> {
            var json = JsonParser.parseString(text).getAsJsonObject();
            Item input = item(json.getAsJsonObject("ingredient").get("item").getAsString());
            var result = json.getAsJsonObject("result");
            ItemStack expected = new ItemStack(item(result.get("id").getAsString()), result.get("count").getAsInt());
            List<RecipeHolder<SmeltingRecipe>> found = recipesFor(server, input);
            if (found.size() != 1 || !ItemStack.matches(expected, found.getFirst().value().getResultItem(server.registryAccess()))) {
                problems.add(file + " -> " + found);
            }
        });
        assertEquals(List.of(), problems);
    }

    @Test
    void skippedRecipesReallyExistInMinecraft(MinecraftServer server) {
        SmeltingRecipes.ALREADY_IN_MINECRAFT.values().stream().flatMap(List::stream).forEach(input -> {
            List<RecipeHolder<SmeltingRecipe>> found = recipesFor(server, input);
            assertEquals(1, found.size(), input.toString());
            assertEquals("minecraft", found.getFirst().id().getNamespace());
        });
    }

    @Test
    void brickBurningBoxCanBeCrafted(MinecraftServer server) {
        assertTrue(server.getRecipeManager().byKey(GregTech.id("burning_box/solid/brick")).isPresent());
    }

    private static List<RecipeHolder<SmeltingRecipe>> recipesFor(MinecraftServer server, Item input) {
        return server.getRecipeManager()
                .getRecipesFor(RecipeType.SMELTING, new SingleRecipeInput(new ItemStack(input)), server.overworld());
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }
}
