package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.registry.GTGadgets;
import gregtech.registry.OldItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Crafts all small things like the original. */
@ExtendWith(EphemeralTestServerProvider.class)
class GadgetCraftingTest {
    /** Nothing grows it yet. */
    private static final String DRY_GRASS = "itemGrassDry";

    @Test
    void makesTheSameAsInTheOriginal(MinecraftServer server) {
        List<JsonObject> recipes = OriginalGrid.recipesFor(output -> output.get("item").getAsString().equals(OldItems.SMALL_THINGS)
                && GTGadgets.smallThings().containsKey(output.get("meta").getAsInt())
                || output.get("item").getAsString().equals("minecraft:compass")).filter(recipe -> !recipe.toString().contains("stickIronMagnetic")).toList();
        assertEquals(4 + 1 + 2 + 10 + 3 + 1 + 5, recipes.size());
        int waiting = 0;
        for (JsonObject recipe : recipes) {
            ItemStack expected = OriginalGrid.output(recipe.getAsJsonObject("output"));
            Optional<ItemStack> result = OriginalGrid.craft(server, recipe);
            if (result.isEmpty()) {
                assertTrue(recipe.toString().contains(DRY_GRASS), recipe::toString);
                waiting++;
            } else {
                assertTrue(ItemStack.matches(expected, result.get()), () -> recipe + " became " + result.get());
            }
        }
        // Phosphorus and phosphor are one recipe here, and so are the five compasses.
        Map<ResourceLocation, String> files = new HashMap<>();
        GadgetData.addTo(files);
        assertEquals(recipes.size() - waiting - 2 - 4, files.keySet().stream().filter(file -> file.getPath().startsWith("recipe/")).count());
    }

    @Test
    void everythingOfTheOriginalThatNobodyElseHasExists(MinecraftServer server) {
        int[][] ranges = {{0, 4}, {1998, 1999}, {5000, 5000}, {5002, 5015}, {5999, 5999}, {7990, 7998}, {8000, 8009}, {8500, 8509}, {9000, 9000}, {9998, 10_004},
                {11_000, 11_004}, {13_000, 13_003}};
        for (int[] range : ranges) {
            for (int id = range[0]; id <= range[1]; id++) assertEquals(1, OldItems.find(OldItems.SMALL_THINGS, id).size(), "number " + id);
        }
        for (int id : new int[] {30_280, 30_287, 30_380, 30_387}) assertEquals(1, OldItems.find(OldItems.TECHNOLOGICAL, id).size());
    }

    /** A loot table in a file that the game cannot read would only be a line in the log. */
    @Test
    void lootTablesHaveEverythingThatExists(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        GadgetData.addTo(files);
        Map.of(GTGadgets.FLAWLESS_GEMS, 20, GTGadgets.GEMS, 170, GTGadgets.MISC, 35, GTGadgets.SAPLINGS, 25, GTGadgets.SEEDS, 24).forEach((table, least) -> {
            String content = files.get(table.withPrefix("loot_table/").withSuffix(".json"));
            int entries = content.split("minecraft:item").length - 1;
            assertTrue(entries >= least, table + " has " + entries);
        });
    }
}
