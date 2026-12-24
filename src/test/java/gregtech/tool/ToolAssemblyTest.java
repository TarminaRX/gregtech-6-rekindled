package gregtech.tool;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.Crafting;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Puts heads on rods and compares the tools with those of the original. */
@ExtendWith(EphemeralTestServerProvider.class)
class ToolAssemblyTest {

    @Test
    void headsGoOnTheSameRodsAsInTheOriginal(MinecraftServer server) {
        int compared = 0;
        for (JsonElement element : ReferenceRecipes.read("recipes/gt.recipe.toolhead.json.gz")
                .getAsJsonObject().getAsJsonArray("recipes")) {
            JsonObject original = element.getAsJsonObject().getAsJsonArray("outputs").get(0).getAsJsonObject();
            ItemStack expected = OriginalTools.read(original).orElse(ItemStack.EMPTY);
            if (expected.isEmpty()) continue;

            JsonArray inputs = element.getAsJsonObject().getAsJsonArray("inputs");
            ItemStack head = stack(inputs.get(0).getAsJsonObject());
            Material rod = material(inputs.get(2).getAsJsonObject());
            ItemStack tool = Crafting.craft(server, 2, 1, head, MaterialItemLookup.stack("stick", rod, 1));
            assertTrue(tool.is(expected.getItem()), () -> original + " became " + tool);
            Material headMaterial = expected.get(GTDataComponents.TOOL_MATERIALS).head();
            assertEquals(new ToolMaterials(headMaterial, rod), tool.get(GTDataComponents.TOOL_MATERIALS));
            assertEquals(OriginalTools.durability(original), ToolWear.maximum(tool), original.toString());
            compared++;
        }
        // Five tools that need no advanced material, both hammers, four that do, and the magnifying glass.
        assertEquals(5 * 773 + 625 + 138 + 4 * 521 + 184, compared);
    }

    @Test
    void refusesOtherRodsAndMakesSoftHammersOfSoftHeads(MinecraftServer server) {
        ItemStack head = stack("toolHeadHammer", "Bronze");
        assertTrue(Crafting.craft(server, 2, 1, head, stack("stick", "Bronze")).isEmpty());
        assertTrue(Crafting.craft(server, 2, 1, stack("toolHeadHammer", "Rubber"), new ItemStack(Items.STICK)).is(GTTools.SOFT_HAMMER));
    }

    @Test
    void mixedRocksDoNotWork(MinecraftServer server) {
        ItemStack stone = stack("rockGt", "Stone");
        ItemStack slate = stack("rockGt", "Slate");
        ItemStack none = ItemStack.EMPTY;
        assertTrue(Crafting.craft(
                server, 3, 3, stone, stone, none, stone, slate, new ItemStack(Items.STICK), stone, stone, none).isEmpty());
    }

    private static Material material(JsonObject stack) {
        return MaterialCatalog.get().material(stack.get("material").getAsString());
    }

    private static ItemStack stack(JsonObject stack) {
        return stack(stack.get("prefix").getAsString(), stack.get("material").getAsString());
    }

    private static ItemStack stack(String form, String material) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), 1);
    }
}
