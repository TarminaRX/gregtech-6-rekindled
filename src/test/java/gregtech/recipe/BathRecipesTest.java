package gregtech.recipe;

import com.google.gson.JsonObject;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.ProcessingStep;
import gregtech.recipe.exported.ExportedRecipes;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Compares the bath with all 59,855 recipes that the original has for it. */
@ExtendWith(EphemeralTestServerProvider.class)
class BathRecipesTest {
    /** Without what depends on the item that goes in, which the export cannot list. */
    private static final RecipeMap LISTED = new RecipeMap(BathRecipes.BATH.settings(), List.of(BathRecipes.BATH.sources().getFirst()));

    private static final Map<String, Integer> FIXED_MISSING = Map.of("panels", 2496, "building blocks", 416, "wood", 102, "randomtools", 57,
            "food", 37, "circuits", 23, "block.grass", 19, "storage blocks", 12, "chipsets of BuildCraft", 8);

    private static String groupOf(JsonObject stack) {
        String name = RecipeComparison.shortName(stack);
        if (name.equals("multitileentity")) return stack.has("prefix") ? "pipes and wires" : "panels";
        if (name.equals("multiitem.technological")) return stack.get("meta").getAsInt() % 100 < 80 ? "circuits" : "chipsets of BuildCraft";
        if (name.equals("meta.ingotHot")) return "hot ingots";
        return HeatMachineRecipesTest.groupOf(stack);
    }

    @Test
    void doesTheSameAsTheOriginal(MinecraftServer server) {
        RecipeComparison fixed = RecipeComparison.of(LISTED, BathRecipesTest::groupOf);
        int same = fixed.assertSame();
        assertEquals(FIXED_MISSING, fixed.missing(), same + " fixed recipes are the same");
        assertEquals(6500, same);
    }

    @Test
    void changesMaterialsLikeTheOriginal(MinecraftServer server) {
        RecipeComparison all = RecipeComparison.withRules(LISTED, BathRecipesTest::groupOf);
        int same = all.assertSame();
        all.assertNothingElse();
        for (String ore : List.of("Gold", "Galena", "Iron", "Uranium", "Coal")) {
            for (String form : List.of("crushed", "crushedTiny")) {
                for (String chemical : List.of("SodiumPersulfate", "PotassiumPersulfate", "Firestone", "Pyrotheum", "Octine", "Salt")) {
                    for (String dust : List.of("dust", "dustTiny")) {
                        all.assertKnown(new MachineInputs(List.of(stack(form, ore, 64), stack(dust, chemical, 64)), List.of(fluid("water", 10_000))));
                    }
                }
            }
        }
        // Blocks of plates, ingots and gems, planks, and hot ingots, which machines of the original do not know either.
        Map<String, Integer> missing = new HashMap<>(FIXED_MISSING);
        missing.merge("storage blocks", 1200, Integer::sum);
        missing.merge("wood", 14, Integer::sum);
        missing.put("hot ingots", 40);
        assertEquals(missing, all.missing(), same + " recipes are the same");
        assertEquals(55_431, same);
    }

    /** Machines look for recipes often, so no ingredient may lead to a long list. */
    @Test
    void searchesAreShort(MinecraftServer server) {
        ExportedRecipes exported = ExportedRecipes.of("gt.recipe.bath");
        int longest = new IndexedRecipes(exported.recipes()).longestSearch();
        assertTrue(longest <= 60, "Compares " + longest);
    }

    private static ItemStack stack(String form, String material, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
    }

    private static FluidStack fluid(String name, int amount) {
        return new FluidStack(GTFluids.get(name), amount);
    }

    private static Optional<MachineRecipe> find(FluidStack fluid, ItemStack... items) {
        return BathRecipes.BATH.find(null, new MachineInputs(List.of(items), List.of(fluid)));
    }

    /** The original goes through ordinary recipes first and waits for them, even if there is too little of something. */
    @Test
    void ordinaryRecipesComeFirst(MinecraftServer server) {
        FluidStack red = fluid("dye.chemical.red", 1000);
        ItemStack boots = new ItemStack(Items.LEATHER_BOOTS);
        assertTrue(find(red, boots).isPresent());
        assertTrue(find(red, boots, new ItemStack(Items.WHITE_WOOL)).orElseThrow().outputs().getFirst().item().is(Items.RED_WOOL));
        assertTrue(find(fluid("dye.chemical.red", 8), boots, new ItemStack(Items.WHITE_WOOL)).isEmpty());
        assertTrue(find(red, new ItemStack(Items.IRON_BOOTS), boots).isEmpty(), "Iron takes no dye and blocks the rest");
        assertTrue(find(fluid("dye.chemical.red", 143), boots).isEmpty());
    }

    /** Zinc and steel do not mix in a crucible, and melting galvanized steel gives ordinary steel. */
    @Test
    void onlyABathGalvanizesSteel(MinecraftServer server) {
        Material galvanized = MaterialCatalog.get().material("SteelGalvanized");
        assertEquals(List.of(), galvanized.alloyRecipes());
        assertEquals("Steel", galvanized.resultOf(ProcessingStep.SMELTING).material());

        for (String steel : List.of("Steel", "MeteoricSteel", "Knightmetal")) {
            for (String form : List.of("ingot", "plate", "stick", "screw")) {
                ItemStack result = find(fluid("molten.zinc", 1000), stack(form, steel, 1)).orElseThrow().outputs().getFirst().item();
                assertTrue(ItemStack.matches(stack(form, "SteelGalvanized", 1), result), form + " of " + steel);
            }
        }
        assertTrue(find(fluid("molten.zinc", 1000), stack("plate", "Iron", 1)).isEmpty());
        assertTrue(find(fluid("molten.zinc", 1000), stack("dust", "Steel", 1)).isEmpty());
        MachineRecipe gear = find(fluid("molten.zinc", 1000), stack("gearGt", "Steel", 1)).orElseThrow();
        assertEquals(64, gear.fluidInputs().getFirst().getAmount());
        assertEquals(576, gear.duration());
    }

    @Test
    void automationBringsWhatTheOriginalTakes(MinecraftServer server) {
        for (ItemStack taken : List.of(stack("plate", "Steel", 1), stack("crushed", "Gold", 1), stack("dustTiny", "Firestone", 1), stack("dust", "Oak", 1),
                new ItemStack(Items.APPLE), new ItemStack(Items.IRON_BOOTS), new ItemStack(Items.WHITE_WOOL), new ItemStack(Items.SUGAR_CANE))) {
            assertTrue(BathRecipes.BATH.accepts(null, taken), taken.toString());
        }
        for (ItemStack refused : List.of(new ItemStack(Items.STONE), new ItemStack(Items.ARROW), new ItemStack(Items.MUSHROOM_STEW), stack("plate", "Tin", 1))) {
            assertFalse(BathRecipes.BATH.accepts(null, refused), refused.toString());
        }
        for (String fluid : List.of("water", "molten.zinc", "mercury", "seedoil", "potion.speed", "indigo", "chlorine", "holywater")) {
            assertTrue(BathRecipes.BATH.accepts(null, fluid(fluid, 1)), fluid);
        }
        assertFalse(BathRecipes.BATH.accepts(null, fluid("molten.tungsten", 1)));
    }
}
