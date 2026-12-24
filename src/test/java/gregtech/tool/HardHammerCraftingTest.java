package gregtech.tool;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Compares the recipes for hammers with those of the original. */
@ExtendWith(EphemeralTestServerProvider.class)
class HardHammerCraftingTest {
    private static final int ORIGINAL_ID = 12;
    private static final Pattern DURABILITY = Pattern.compile("j:(\\d+)");
    /** Handles that the original crafts from something without a rod form, or from a whole group. */
    private static final Map<String, String> HANDLE_OF_ROD = Map.of(
            "stickAnyWood", "AnyWood", "stickPetrifiedWood", "PetrifiedWood", "stickAnyPlastic", "AnyPlastic");
    private static final Map<String, String> ROD_IN_GROUP = Map.of(
            "stickAnyWood", "Oak", "stickPetrifiedWood", "PetrifiedWood", "stickAnyPlastic", "Plastic");

    @Test
    void headsGoOnTheSameRodsAsInTheOriginal(MinecraftServer server) {
        List<JsonObject> recipes = objects(ReferenceRecipes.read("recipes/gt.recipe.toolhead.json.gz")
                .getAsJsonObject().getAsJsonArray("recipes"))
                .filter(recipe -> isHammer(recipe.getAsJsonArray("outputs").get(0).getAsJsonObject()))
                .toList();
        assertEquals(625, recipes.size());

        for (JsonObject recipe : recipes) {
            JsonArray inputs = recipe.getAsJsonArray("inputs");
            Material head = material(inputs.get(0));
            Material rod = material(inputs.get(2));
            ItemStack hammer = craft(server, 2, 1, stack("toolHeadHammer", head), stack("stick", rod)).orElseThrow(
                    () -> new AssertionError("Cannot put " + head.name() + " on " + rod.name()));
            assertEquals(new ToolMaterials(head, rod), hammer.get(GTDataComponents.TOOL_MATERIALS));
            assertEquals(durability(recipe.getAsJsonArray("outputs").get(0)), ToolWear.maximum(hammer), head.name());
        }
    }

    @Test
    void refusesOtherRodsAndSoftHeads(MinecraftServer server) {
        MaterialCatalog catalog = MaterialCatalog.get();
        ItemStack head = stack("toolHeadHammer", catalog.material("Bronze"));
        assertTrue(craft(server, 2, 1, head, stack("stick", catalog.material("Bronze"))).isEmpty());
        assertTrue(craft(server, 2, 1, stack("toolHeadHammer", catalog.material("Rubber")), new ItemStack(Items.STICK)).isEmpty());
    }

    @Test
    void rocksMakeTheSameHammersAsInTheOriginal(MinecraftServer server) {
        List<JsonObject> recipes = craftingRecipes(Output.HAMMER);
        assertEquals(316, recipes.size());

        for (JsonObject recipe : recipes) {
            JsonArray inputs = recipe.getAsJsonArray("inputs");
            Material rock = MaterialCatalog.get().material(inputs.get(0).getAsJsonObject().get("ore").getAsString().substring("rockGt".length()));
            JsonObject rodInput = inputs.get(5).getAsJsonObject();
            String rodName = rodInput.has("ore") ? rodInput.get("ore").getAsString() : "bone";
            ItemStack rod = rodName.equals("bone")
                    ? new ItemStack(Items.BONE)
                    : stack("stick", MaterialCatalog.get().material(ROD_IN_GROUP.get(rodName)));

            ItemStack x = stack("rockGt", rock);
            ItemStack none = ItemStack.EMPTY;
            ItemStack hammer = craft(server, 3, 3, x, x, none, x, x, rod, x, x, none).orElseThrow(
                    () -> new AssertionError("No hammer from " + rock.name()));
            Material handle = MaterialCatalog.get().material(HANDLE_OF_ROD.getOrDefault(rodName, "Bone"));
            assertEquals(new ToolMaterials(rock, handle), hammer.get(GTDataComponents.TOOL_MATERIALS));
            assertEquals(durability(recipe.get("output")), ToolWear.maximum(hammer), rock.name());
        }
    }

    @Test
    void mixedRocksDoNotWork(MinecraftServer server) {
        ItemStack stone = stack("rockGt", MaterialCatalog.get().material("Stone"));
        ItemStack slate = stack("rockGt", MaterialCatalog.get().material("Slate"));
        ItemStack none = ItemStack.EMPTY;
        assertTrue(craft(server, 3, 3, stone, stone, none, stone, slate, new ItemStack(Items.STICK), stone, stone, none).isEmpty());
    }

    @Test
    void ingotsMakeTheSameHeadsAsInTheOriginal(MinecraftServer server) {
        List<JsonObject> recipes = craftingRecipes(Output.HEAD).stream()
                .filter(recipe -> recipe.toString().contains("craftingToolHardHammer"))
                .toList();
        assertEquals(193, recipes.size());

        ItemStack hammer = GTTools.HARD_HAMMER.get().create(ToolMaterials.of("Stone", "Wood"));
        for (JsonObject recipe : recipes) {
            Material material = material(recipe.get("output"));
            ItemStack x = stack("ingot", material);
            ItemStack none = ItemStack.EMPTY;
            ItemStack head = craft(server, 3, 3, x, x, none, x, x, hammer, x, x, none).orElseThrow(
                    () -> new AssertionError("No head from " + material.name()));
            assertEquals(new Content(MaterialCatalog.get().form("toolHeadHammer"), material),
                    MaterialItemLookup.contentOf(head).orElseThrow());
        }
        long ownRecipes = server.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING).stream()
                .filter(holder -> holder.id().getPath().startsWith("tool_head_hammer/"))
                .count();
        assertEquals(193, ownRecipes);
    }

    private enum Output { HAMMER, HEAD }

    private static List<JsonObject> craftingRecipes(Output wanted) {
        return ReferenceRecipes.readMatching("crafting.json.gz", recipe -> {
            if (!recipe.has("output")) return false;
            JsonObject output = recipe.getAsJsonObject("output");
            return switch (wanted) {
                case HAMMER -> isHammer(output);
                case HEAD -> output.has("prefix") && output.get("prefix").getAsString().equals("toolHeadHammer");
            };
        });
    }

    private static boolean isHammer(JsonObject output) {
        return output.get("item").getAsString().equals("gregtech:gt.metatool.01")
                && output.get("meta").getAsInt() == ORIGINAL_ID;
    }

    private static Optional<ItemStack> craft(MinecraftServer server, int width, int height, ItemStack... grid) {
        CraftingInput input = CraftingInput.of(width, height, Arrays.asList(grid));
        Optional<RecipeHolder<CraftingRecipe>> recipe =
                server.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, server.overworld());
        return recipe.map(holder -> holder.value().assemble(input, server.registryAccess()));
    }

    private static long durability(JsonElement output) {
        Matcher matcher = DURABILITY.matcher(output.getAsJsonObject().get("nbt").getAsString());
        // The original does not write a durability of 0 and later reads that as 1.
        return matcher.find() ? Long.parseLong(matcher.group(1)) : 1;
    }

    private static Material material(JsonElement stack) {
        return MaterialCatalog.get().material(stack.getAsJsonObject().get("material").getAsString());
    }

    private static ItemStack stack(String form, Material material) {
        return MaterialItemLookup.stack(form, material, 1);
    }

    private static Stream<JsonObject> objects(JsonArray array) {
        return ReferenceRecipes.stream(array).map(JsonElement::getAsJsonObject);
    }
}
