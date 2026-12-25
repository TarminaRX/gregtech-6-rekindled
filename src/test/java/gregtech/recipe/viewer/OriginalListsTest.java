package gregtech.recipe.viewer;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.item.FluidDisplayItem;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.MachineRecipe;
import gregtech.recipe.RecipeInput;
import gregtech.recipe.RecipeOutput;
import gregtech.recipe.ReferenceRecipes;
import gregtech.recipe.exported.ExportedRecipe;
import gregtech.recipe.exported.ExportedRecipes;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The pages that NEI only used to tell players something, against the export and the original's data, both ways. */
@ExtendWith(EphemeralTestServerProvider.class)
class OriginalListsTest {
    private static final com.google.gson.Gson GSON = new com.google.gson.Gson();

    /** Every pair of an ingredient and an alloy that the original listed is on the page, and nothing else is. */
    @Test
    void alloysAreThoseOfTheOriginal(MinecraftServer server) {
        Set<String> shown = new TreeSet<>();
        List<MachineRecipe> recipes = OriginalLists.alloys().toList();
        for (MachineRecipe recipe : recipes) {
            String alloy = materialOf(recipe.outputs().getFirst().item()).orElseThrow();
            for (RecipeInput input : recipe.inputs()) materialOf(input.item()).ifPresent(ingredient -> shown.add(ingredient + " in " + alloy));
            assertTrue(OriginalLists.alloyTemperature(recipe) > 0, "No temperature for " + alloy);
        }
        // GT6_Main lists the mixtures of materials.json, which alloys.json, the list of crucibles, does not always have.
        Set<String> original = new TreeSet<>();
        Set<String> crucibles = new TreeSet<>();
        MaterialCatalog catalog = MaterialCatalog.get();
        for (JsonElement entry : ReferenceRecipes.read("alloys.json").getAsJsonArray()) {
            for (JsonElement alloy : entry.getAsJsonObject().getAsJsonArray("alloys")) {
                crucibles.add(catalog.material(entry.getAsJsonObject().get("material").getAsString()).name() + " in " + catalog.material(alloy.getAsString()).name());
            }
        }
        for (JsonElement entry : ReferenceRecipes.read("materials.json").getAsJsonArray()) {
            JsonObject made = entry.getAsJsonObject();
            // The original does not ask whether the alloy itself is hidden, only its parts.
            if (!made.has("alloyRecipes")) continue;
            for (JsonElement mixture : made.getAsJsonArray("alloyRecipes")) {
                List<JsonObject> parts = mixture.getAsJsonObject().getAsJsonArray("parts").asList().stream().map(JsonElement::getAsJsonObject).toList();
                // NEI leaves out a mixture with a hidden part, or one that is neither dust nor ingot, such as lava.
                boolean isShown = parts.stream().allMatch(part -> {
                    Material material = catalog.material(part.get("material").getAsString());
                    return material.name().equals("Air") || !material.hidden()
                            && !OriginalStacks.dustOrIngot(material, part.get("amount").getAsLong()).isEmpty();
                });
                for (JsonObject part : parts) {
                    String pair = catalog.material(part.get("material").getAsString()).name() + " in " + catalog.material(made.get("name").getAsString()).name();
                    if (isShown) original.add(pair);
                }
            }
        }
        GregTech.LOGGER.info("Mixtures that the crucibles do not know: {}; and the other way: {}", difference(original, crucibles), difference(crucibles, original));
        GregTech.LOGGER.info("{} recipes for alloys with {} pairs, the original has {}", recipes.size(), shown.size(), original.size());
        assertEquals(Set.of(), difference(original, shown), "In materials.json but not shown");
        assertEquals(Set.of(), difference(shown, original), "Shown but not in materials.json");
    }

    @Test
    void meltingFollowsWhatItemsAreMadeOf(MinecraftServer server) {
        Material copper = MaterialCatalog.get().material("Copper");
        MachineRecipe plate = OriginalLists.melting(MaterialItemLookup.stack("plate", copper, 1)).orElseThrow();
        assertTrue(ItemStack.matches(MaterialItemLookup.stack("ingot", copper, 1), plate.outputs().getFirst().item()), plate.toString());
        assertEquals(copper.meltingPoint(), OriginalLists.meltingTemperature(plate));
        assertTrue(OriginalLists.melting(new ItemStack(Items.DIRT)).isEmpty() || !OriginalLists.melting(new ItemStack(Items.DIRT)).get().outputs().isEmpty());
        GregTech.LOGGER.info("{} things melt in a crucible", OriginalLists.melting().count());
    }

    /** Ores by the material of their first ingredient, with the materials of what comes out on the side. */
    @Test
    void byproductsAreThoseOfTheOriginal(MinecraftServer server) {
        Map<String, Set<String>> shown = new TreeMap<>();
        OriginalLists.byproducts().forEach(recipe -> shown.put(materialOf(recipe.inputs().getFirst().item()).orElseThrow(), materialsOf(recipe.outputs())));
        Map<String, Set<String>> original = new TreeMap<>();
        Map<String, Integer> missing = new TreeMap<>();
        for (ExportedRecipe recipe : exported("byproductlist")) {
            if (recipe.outputs().stream().anyMatch(output -> output == null || ExportedRecipes.itemsFor(output).isEmpty())) {
                missing.merge(recipe.inputs().getFirst().material(), 1, Integer::sum);
                continue;
            }
            original.put(recipe.inputs().getFirst().material(), recipe.outputs().stream().map(ExportedRecipe.Stack::material).collect(Collectors.toCollection(TreeSet::new)));
        }
        GregTech.LOGGER.info("{} ores list byproducts, the original {}; {} wait for items: {}", shown.size(), original.size(), missing.size(), missing);
        assertEquals(Map.of(), differences(original, shown), "Differ from the original");
    }

    @Test
    void bedrockOresAreThoseOfTheOriginal(MinecraftServer server) {
        Map<String, Set<String>> shown = new TreeMap<>();
        OriginalLists.bedrockOres().forEach(recipe -> shown.put(materialOf(recipe.inputs().getFirst().item()).orElse("bedrock"), yieldsOf(recipe.outputs())));
        Map<String, Set<String>> original = new TreeMap<>();
        for (ExportedRecipe recipe : exported("bedrockorelist")) {
            ExportedRecipe.Stack input = recipe.inputs().getFirst();
            Set<String> yields = new TreeSet<>();
            for (int i = 0; i < recipe.outputs().size(); i++) {
                ExportedRecipe.Stack output = recipe.outputs().get(i);
                yields.add((output.material() == null ? "stone" : output.material()) + "@" + recipe.chances().get(i));
            }
            original.put(input.material() == null ? "bedrock" : input.material(), yields);
        }
        GregTech.LOGGER.info("{} kinds of bedrock with ores, the original {}", shown.size(), original.size());
        assertEquals(Map.of(), differences(original, shown), "Differ from the original");
    }

    /** By head and rod, as each kind of head makes one kind of tool, and the handle is the material of the rod. */
    @Test
    void toolHeadsAreThoseOfTheOriginal(MinecraftServer server) {
        Set<String> shown = OriginalLists.toolHeads().map(recipe -> name(recipe.inputs().getFirst().item()) + " on " + name(recipe.inputs().getLast().item()))
                .collect(Collectors.toCollection(TreeSet::new));
        Set<String> original = new TreeSet<>();
        Map<String, Integer> missing = new TreeMap<>();
        for (ExportedRecipe recipe : exported("toolhead")) {
            ExportedRecipe.Stack head = recipe.inputs().getFirst();
            ExportedRecipe.Stack rod = recipe.inputs().getLast();
            var heads = ExportedRecipes.itemsFor(head);
            var rods = ExportedRecipes.itemsFor(rod);
            if (heads.isEmpty() || rods.isEmpty()) missing.merge(heads.isEmpty() ? head.prefix() : rod.item() + ":" + rod.meta(), 1, Integer::sum);
            else original.add(name(new ItemStack(heads.iterator().next())) + " on " + name(new ItemStack(rods.iterator().next())));
        }
        GregTech.LOGGER.info("{} tool heads shown, the original {}; waiting for items: {}", shown.size(), original.size(), missing);
        assertEquals(Set.of(), difference(original, shown), "Heads of the original that are not shown");
        assertEquals(Set.of(), difference(shown, original), "Heads that the original does not show");
    }

    /** Everything the original wrote by hand is there, unless it needs an item that does not exist here. */
    @Test
    void explanationsAreComplete(MinecraftServer server) {
        for (String map : ViewedMaps.EXPLAINED) {
            ExportedExplanations.Loaded loaded = ExportedExplanations.of(map);
            long fakes = exported(map.substring("gt.recipe.".length())).stream().filter(ExportedRecipe::fake).count();
            int skipped = loaded.skipped().values().stream().mapToInt(Integer::intValue).sum();
            GregTech.LOGGER.info("{} explains {} of {}; waiting for {}", map, loaded.recipes().size(), fakes, loaded.skipped());
            assertEquals(fakes, loaded.recipes().size() + skipped, map);
            assertTrue(loaded.recipes().size() > 0, map);
        }
    }

    private static List<ExportedRecipe> exported(String map) {
        JsonObject file = ReferenceRecipes.read("recipes/gt.recipe." + map + ".json.gz").getAsJsonObject();
        return file.getAsJsonArray("recipes").asList().stream().map(recipe -> GSON.fromJson(recipe, ExportedRecipe.class)).toList();
    }

    private static Set<String> materialsOf(List<RecipeOutput> outputs) {
        return outputs.stream().flatMap(output -> materialOf(output.item()).stream()).collect(Collectors.toCollection(TreeSet::new));
    }

    private static Set<String> yieldsOf(List<RecipeOutput> outputs) {
        return outputs.stream().map(output -> materialOf(output.item()).orElse("stone") + "@" + output.chance()).collect(Collectors.toCollection(TreeSet::new));
    }

    private static Optional<String> materialOf(ItemStack stack) {
        if (stack.getItem() instanceof FluidDisplayItem) return Optional.of("Air");
        return MaterialItemLookup.contentOf(stack).map(content -> content.material().name());
    }

    private static String name(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
    }

    private static Set<String> difference(Set<String> one, Set<String> other) {
        Set<String> left = new TreeSet<>(one);
        left.removeAll(other);
        return left;
    }

    private static Map<String, String> differences(Map<String, Set<String>> original, Map<String, Set<String>> shown) {
        Map<String, String> wrong = new TreeMap<>();
        Set<String> keys = new HashSet<>(original.keySet());
        keys.addAll(shown.keySet());
        for (String key : keys) {
            if (!java.util.Objects.equals(original.get(key), shown.get(key))) wrong.put(key, "original " + original.get(key) + ", shown " + shown.get(key));
        }
        return wrong;
    }
}
