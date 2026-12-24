package gregtech.recipe;

import gregtech.recipe.ReferenceRecipes.Entry;
import gregtech.recipe.ReferenceRecipes.Recipe;
import gregtech.registry.GTMaterialItems;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class AnvilRecipesTest {
    private static final Set<String> ORE_FORMS = Set.of("oreRaw", "crushed", "crushedTiny", "crushedPurified",
            "crushedPurifiedTiny", "crushedCentrifuged", "crushedCentrifugedTiny");

    @Test
    void hammeringMatchesTheOriginal(MinecraftServer server) {
        List<Recipe> compared = compareWithReference(server, AnvilRecipes.HAMMER);
        assertEquals(1574, compared.stream().filter(recipe -> isOreProcessing(recipe)).count());
        assertEquals(1680, compared.stream().filter(recipe -> !recipe.isCertain()).count());
        assertEquals(9216, compared.size());
    }

    @Test
    void nothingElseIsLeftOut(MinecraftServer server) {
        List<Recipe> all = ReferenceRecipes.onDemand("anvil");
        assertEquals(12, all.stream().filter(AnvilRecipesTest::usesEnergyCrystal).count());
        assertEquals(9228, all.size());
        assertEquals(List.of(), ReferenceRecipes.orderDependent("anvil"));
    }

    @Test
    void bendingMatchesTheOriginal(MinecraftServer server) {
        assertEquals(723, compareWithReference(server, AnvilRecipes.BEND_BIG).size());
        assertEquals(507, compareWithReference(server, AnvilRecipes.BEND_SMALL).size());
    }

    @Test
    void addsNoRecipesTheOriginalLacks(MinecraftServer server) {
        for (RecipeMap map : List.of(AnvilRecipes.HAMMER, AnvilRecipes.BEND_BIG, AnvilRecipes.BEND_SMALL)) {
            Set<Entry> known = new HashSet<>();
            ReferenceRecipes.onDemand(map.name()).stream()
                    .filter(recipe -> recipe.inputs().size() == 1)
                    .forEach(recipe -> known.add(recipe.inputs().getFirst()));

            List<Entry> unknown = new ArrayList<>();
            GTMaterialItems.all().forEach((form, items) -> items.values().forEach(item -> {
                ItemStack stack = item.toStack();
                boolean found = map.find(server.overworld(), List.of(stack, ItemStack.EMPTY)).isPresent();
                if (found && !known.contains(Entry.of(stack))) unknown.add(Entry.of(stack));
            }));
            assertEquals(List.of(), unknown, map.name());
        }
    }

    @Test
    void worksInEitherSlotButOnlyAlone(MinecraftServer server) {
        ItemStack rawCopper = new Entry("oreRaw", "Copper", 5).toStack();
        assertTrue(find(server, rawCopper, ItemStack.EMPTY).isPresent());
        assertTrue(find(server, ItemStack.EMPTY, rawCopper).isPresent());
        assertTrue(find(server, rawCopper, rawCopper.copy()).isEmpty());
    }

    @Test
    void knowsWhatBelongsOnAnAnvil(MinecraftServer server) {
        assertTrue(AnvilRecipes.accepts(new Entry("oreRaw", "Copper", 1).toStack()));
        assertTrue(!AnvilRecipes.accepts(new Entry("dust", "Copper", 1).toStack()));
    }

    /** Checks every reference recipe whose items exist, including its chances, and returns those it checked. */
    private static List<Recipe> compareWithReference(MinecraftServer server, RecipeMap map) {
        Set<Recipe> skipped = new HashSet<>(ReferenceRecipes.orderDependent(map.name()));
        List<Recipe> compared = ReferenceRecipes.onDemand(map.name()).stream()
                .filter(recipe -> !usesEnergyCrystal(recipe))
                .filter(recipe -> !skipped.contains(recipe))
                .toList();

        List<String> differences = new ArrayList<>();
        for (Recipe expected : compared) {
            List<ItemStack> slots = new ArrayList<>(expected.inputs().stream().map(Entry::toStack).toList());
            while (slots.size() < map.settings().inputSlots()) slots.add(ItemStack.EMPTY);
            Optional<Recipe> actual = map.find(server.overworld(), slots).map(Recipe::of);
            if (!actual.equals(Optional.of(expected))) differences.add(expected + " but was " + actual);
        }
        assertEquals("", String.join("\n", differences.stream().limit(20).toList()));
        return compared;
    }

    /** Energium gems are rechargeable batteries in the original, not material items. The port has no batteries yet. */
    private static boolean usesEnergyCrystal(Recipe recipe) {
        Entry input = recipe.inputs().getFirst();
        return input.form().startsWith("gem") && input.material().startsWith("Energium");
    }

    private static boolean isOreProcessing(Recipe recipe) {
        return ORE_FORMS.contains(recipe.inputs().getFirst().form());
    }

    private static Optional<MachineRecipe> find(MinecraftServer server, ItemStack first, ItemStack second) {
        return AnvilRecipes.HAMMER.find(server.overworld(), List.of(first, second));
    }
}
