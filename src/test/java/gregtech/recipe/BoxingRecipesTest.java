package gregtech.recipe;

import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.MaterialItemLookup;
import gregtech.material.MaterialCatalog;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Compares boxinators and unboxinators with the export, in both directions. */
@ExtendWith(EphemeralTestServerProvider.class)
class BoxingRecipesTest {
    private static final long NANOSECONDS_PER_SEARCH = 20_000;

    /** What kind of thing an item is that the port does not have yet. */
    private static String groupOf(JsonObject stack) {
        String name = RecipeComparison.shortName(stack);
        if (name.matches("block\\.planks(\\.fireproof)?") && stack.get("meta").getAsInt() == 11) return "crates";
        if (stack.has("prefix") && stack.get("prefix").getAsString().startsWith("block")) return "storage blocks";
        if (name.startsWith("meta.crate.")) return "crates";
        return HeatMachineRecipesTest.groupOf(stack);
    }

    private static void check(RecipeComparison comparison, int same, Map<String, Integer> missing) {
        int compared = comparison.assertSame();
        assertEquals(missing, comparison.missing(), compared + " recipes are the same");
        assertEquals(same, compared);
    }

    @Test
    void boxinator(MinecraftServer server) {
        RecipeComparison comparison = RecipeComparison.withRules(BoxinatorRecipes.BOXINATOR, BoxingRecipesTest::groupOf);
        comparison.assertNothingElse();
        // The other tags are not part of any recipe.
        List<ItemStack> tags = GTSelectorTags.all().stream().map(tag -> tag.toStack()).filter(tag -> BoxinatorRecipes.BOXINATOR.accepts(null, tag)).toList();
        assertEquals(List.of(2, 3, 4, 6, 9).stream().map(number -> GTSelectorTags.all().get(number).get()).toList(), tags.stream().map(ItemStack::getItem).toList());
        tags.forEach(comparison::assertNothingElse);
        for (var partner : List.of(Items.STICK, Items.MINECART)) comparison.assertNothingElse(new ItemStack(partner, 64));
        check(comparison, 7883, Map.of("storage blocks", 10_000, "crates", 8840, "food", 466, "wood", 87, "randomtools", 11, "plants", 2, "shapes of rocks", 2));
    }

    @Test
    void unboxinator(MinecraftServer server) {
        RecipeComparison comparison = RecipeComparison.withRules(UnboxinatorRecipes.UNBOXINATOR, BoxingRecipesTest::groupOf);
        comparison.assertNothingElse();
        // Eight of those that wait only explain random loot in the recipe viewer.
        check(comparison, 9017, Map.of("crates", 5630, "storage blocks", 2802, "plants", 32, "food", 16, "clay in the ground", 6, "randomtools", 5,
                "books", 2, "bottles", 1, "machines, wires and bushes", 1, "wood", 1));
    }

    @Test
    void theTagDecidesWhatBecomesOfNuggets(MinecraftServer server) {
        ItemStack nuggets = MaterialItemLookup.stack("nugget", MaterialCatalog.get().material("Bronze"), 64);
        assertEquals("billet", formMadeOf(nuggets, 6));
        assertEquals("ingot", formMadeOf(nuggets, 9));
        assertEquals("nothing", formMadeOf(nuggets, 4));
        assertEquals("nothing", formMadeOf(nuggets.copyWithCount(5), 6));
        // Automation may bring both, one after the other.
        assertTrue(BoxinatorRecipes.BOXINATOR.accepts(null, nuggets.copyWithCount(1)));
        assertTrue(BoxinatorRecipes.BOXINATOR.accepts(null, GTSelectorTags.all().get(6).toStack()));
        assertFalse(BoxinatorRecipes.BOXINATOR.accepts(null, new ItemStack(Items.DIRT)));
    }

    private static String formMadeOf(ItemStack pieces, int tag) {
        // The order of the slots does not matter.
        return BoxinatorRecipes.BOXINATOR.find(null, new MachineInputs(List.of(GTSelectorTags.all().get(tag).toStack(), pieces), List.of()))
                .map(recipe -> MaterialItemLookup.contentOf(recipe.outputs().getFirst().item()).orElseThrow().form().name()).orElse("nothing");
    }

    @Test
    void searchingIsFast(MinecraftServer server) {
        List<ItemStack> items = BuiltInRegistries.ITEM.stream().map(item -> new ItemStack(item, 64)).toList();
        ItemStack tag = GTSelectorTags.all().get(9).toStack();
        for (RecipeMap map : List.of(BoxinatorRecipes.BOXINATOR, UnboxinatorRecipes.UNBOXINATOR)) {
            long best = Long.MAX_VALUE;
            for (int round = 0; round < 5; round++) {
                long start = System.nanoTime();
                for (ItemStack item : items) map.find(null, new MachineInputs(map.settings().inputSlots() == 1 ? List.of(item) : List.of(item, tag), List.of()));
                best = Math.min(best, (System.nanoTime() - start) / items.size());
            }
            GregTech.LOGGER.info("{} takes {} ns to find a recipe", map.name(), best);
            assertTrue(best < NANOSECONDS_PER_SEARCH, map.name() + " takes " + best + " ns");
        }
    }
}
